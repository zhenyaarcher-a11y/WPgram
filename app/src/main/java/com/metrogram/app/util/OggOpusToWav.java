package com.metrogram.app.util;

import io.github.jaredmdobson.concentus.OpusDecoder;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.RandomAccessFile;

public class OggOpusToWav {
    public static boolean isOggFile(File f) {
        if (f == null || !f.exists() || f.length() < 32) return false;
        try (FileInputStream fis = new FileInputStream(f)) {
            byte[] hdr = new byte[4];
            if (fis.read(hdr) != 4) return false;
            return hdr[0] == 'O' && hdr[1] == 'g' && hdr[2] == 'g' && hdr[3] == 'S';
        } catch (Exception e) {
            return false;
        }
    }

    public static File decodeToWav(File oggFile) {
        if (oggFile == null || !oggFile.exists()) return null;
        File wavFile = new File(oggFile.getAbsolutePath() + ".wav");
        if (wavFile.exists() && wavFile.length() > 44) return wavFile;
        File tmpWav = new File(oggFile.getAbsolutePath() + ".wav.tmp");
        try (FileInputStream fis = new FileInputStream(oggFile);
             FileOutputStream fos = new FileOutputStream(tmpWav)) {
            byte[] data = readAll(fis);
            if (data.length < 32) return null;

            // Write placeholder 44-byte WAV header
            fos.write(new byte[44]);

            int pos = 0;
            int channels = 1;
            int preSkip = 0;
            int packetIndex = 0;
            OpusDecoder decoder = null;
            short[] pcmBuf = new short[5760 * 2];
            byte[] byteBuf = new byte[pcmBuf.length * 2];
            ByteArrayOutputStream packetAcc = new ByteArrayOutputStream();
            long totalPcmBytes = 0;
            long skipRemaining = 0;

            while (pos + 27 <= data.length) {
                if (data[pos] != 'O' || data[pos + 1] != 'g' || data[pos + 2] != 'g' || data[pos + 3] != 'S') {
                    pos++;
                    continue;
                }
                int numSegs = data[pos + 26] & 0xFF;
                if (pos + 27 + numSegs > data.length) break;
                int segTableStart = pos + 27;
                int bodyPos = segTableStart + numSegs;

                for (int i = 0; i < numSegs; i++) {
                    int segLen = data[segTableStart + i] & 0xFF;
                    if (bodyPos + segLen > data.length) {
                        bodyPos = data.length;
                        break;
                    }
                    packetAcc.write(data, bodyPos, segLen);
                    bodyPos += segLen;
                    if (segLen < 255) {
                        byte[] pkt = packetAcc.toByteArray();
                        packetAcc.reset();
                        if (packetIndex == 0) {
                            if (pkt.length >= 19 && pkt[0] == 'O' && pkt[1] == 'p' && pkt[2] == 'u' && pkt[3] == 's') {
                                channels = Math.max(1, Math.min(2, pkt[9] & 0xFF));
                                preSkip = (pkt[10] & 0xFF) | ((pkt[11] & 0xFF) << 8);
                                skipRemaining = (long) preSkip * channels;
                                decoder = new OpusDecoder(48000, channels);
                            }
                        } else if (packetIndex == 1) {
                            // OpusTags - skip
                        } else if (decoder != null && pkt.length > 0) {
                            try {
                                int samples = decoder.decode(pkt, 0, pkt.length, pcmBuf, 0, 5760, false);
                                int totalShorts = samples * channels;
                                int startIdx = 0;
                                if (skipRemaining > 0) {
                                    int skipNow = (int) Math.min(skipRemaining, totalShorts);
                                    startIdx = skipNow;
                                    skipRemaining -= skipNow;
                                }
                                int outLen = 0;
                                for (int s = startIdx; s < totalShorts; s++) {
                                    short v = pcmBuf[s];
                                    byteBuf[outLen++] = (byte) (v & 0xFF);
                                    byteBuf[outLen++] = (byte) ((v >> 8) & 0xFF);
                                }
                                if (outLen > 0) {
                                    fos.write(byteBuf, 0, outLen);
                                    totalPcmBytes += outLen;
                                }
                            } catch (Exception ignored) {}
                        }
                        packetIndex++;
                    }
                }
                pos = bodyPos;
            }
            fos.flush();
            fos.close();
            if (totalPcmBytes <= 0) {
                tmpWav.delete();
                return null;
            }
            writeWavHeader(tmpWav, totalPcmBytes, 48000, channels);
            if (wavFile.exists()) wavFile.delete();
            if (tmpWav.renameTo(wavFile)) return wavFile;
            return tmpWav;
        } catch (Throwable t) {
            if (tmpWav.exists()) tmpWav.delete();
            return null;
        }
    }

    private static void writeWavHeader(File wav, long totalAudioLen, int sampleRate, int channels) throws Exception {
        long totalDataLen = totalAudioLen + 36;
        long byteRate = (long) sampleRate * channels * 2;
        byte[] hdr = new byte[44];
        hdr[0] = 'R'; hdr[1] = 'I'; hdr[2] = 'F'; hdr[3] = 'F';
        hdr[4] = (byte) (totalDataLen & 0xff);
        hdr[5] = (byte) ((totalDataLen >> 8) & 0xff);
        hdr[6] = (byte) ((totalDataLen >> 16) & 0xff);
        hdr[7] = (byte) ((totalDataLen >> 24) & 0xff);
        hdr[8] = 'W'; hdr[9] = 'A'; hdr[10] = 'V'; hdr[11] = 'E';
        hdr[12] = 'f'; hdr[13] = 'm'; hdr[14] = 't'; hdr[15] = ' ';
        hdr[16] = 16; hdr[17] = 0; hdr[18] = 0; hdr[19] = 0;
        hdr[20] = 1; hdr[21] = 0;
        hdr[22] = (byte) channels; hdr[23] = 0;
        hdr[24] = (byte) (sampleRate & 0xff);
        hdr[25] = (byte) ((sampleRate >> 8) & 0xff);
        hdr[26] = (byte) ((sampleRate >> 16) & 0xff);
        hdr[27] = (byte) ((sampleRate >> 24) & 0xff);
        hdr[28] = (byte) (byteRate & 0xff);
        hdr[29] = (byte) ((byteRate >> 8) & 0xff);
        hdr[30] = (byte) ((byteRate >> 16) & 0xff);
        hdr[31] = (byte) ((byteRate >> 24) & 0xff);
        hdr[32] = (byte) (channels * 2); hdr[33] = 0;
        hdr[34] = 16; hdr[35] = 0;
        hdr[36] = 'd'; hdr[37] = 'a'; hdr[38] = 't'; hdr[39] = 'a';
        hdr[40] = (byte) (totalAudioLen & 0xff);
        hdr[41] = (byte) ((totalAudioLen >> 8) & 0xff);
        hdr[42] = (byte) ((totalAudioLen >> 16) & 0xff);
        hdr[43] = (byte) ((totalAudioLen >> 24) & 0xff);
        try (RandomAccessFile raf = new RandomAccessFile(wav, "rw")) {
            raf.seek(0);
            raf.write(hdr);
        }
    }

    private static byte[] readAll(FileInputStream fis) throws Exception {
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        byte[] buf = new byte[16384];
        int n;
        while ((n = fis.read(buf)) > 0) bos.write(buf, 0, n);
        return bos.toByteArray();
    }
}
