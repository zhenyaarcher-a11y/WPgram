package com.metrogram.app.util;

import android.graphics.SurfaceTexture;
import android.hardware.Camera;
import android.media.MediaRecorder;
import android.opengl.EGL14;
import android.opengl.EGLConfig;
import android.opengl.EGLContext;
import android.opengl.EGLDisplay;
import android.opengl.EGLExt;
import android.opengl.EGLSurface;
import android.opengl.GLES11Ext;
import android.opengl.GLES20;
import android.os.Handler;
import android.os.HandlerThread;
import android.view.Surface;
import java.io.File;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;

@SuppressWarnings("deprecation")
public class SquareCameraRecorder {
    private static final int EGL_RECORDABLE_ANDROID = 0x3142;

    private Camera camera;
    private MediaRecorder recorder;
    private HandlerThread glThread;
    private Handler glHandler;
    private volatile boolean running = false;

    private EGLDisplay eglDisplay = EGL14.EGL_NO_DISPLAY;
    private EGLContext eglContext = EGL14.EGL_NO_CONTEXT;
    private EGLConfig eglConfig;
    private EGLSurface encSurface = EGL14.EGL_NO_SURFACE;
    private EGLSurface prevSurface = EGL14.EGL_NO_SURFACE;

    private int oesTexId = 0;
    private SurfaceTexture camSt;
    private int program = 0;
    private int aPosLoc, aTexLoc, uStMatrixLoc, uCropLoc;
    private FloatBuffer quadBuf;

    private final float[] stMatrix = new float[16];
    private float cropScaleX = 1f, cropScaleY = 1f;
    private int prevW = 480, prevH = 480;
    private volatile int maxAmplitude = 0;

    private static final float[] QUAD = {
        -1f, -1f, 0f, 0f,
         1f, -1f, 1f, 0f,
        -1f,  1f, 0f, 1f,
         1f,  1f, 1f, 1f
    };

    private static final String VS =
        "attribute vec2 aPos;\n" +
        "attribute vec2 aTex;\n" +
        "uniform mat4 uStMatrix;\n" +
        "uniform vec2 uCrop;\n" +
        "varying vec2 vTex;\n" +
        "void main() {\n" +
        "  gl_Position = vec4(aPos, 0.0, 1.0);\n" +
        "  vec2 centered = (aTex - 0.5) * uCrop + 0.5;\n" +
        "  vTex = (uStMatrix * vec4(centered, 0.0, 1.0)).xy;\n" +
        "}\n";

    private static final String FS =
        "#extension GL_OES_EGL_image_external : require\n" +
        "precision mediump float;\n" +
        "varying vec2 vTex;\n" +
        "uniform samplerExternalOES sTex;\n" +
        "void main() {\n" +
        "  gl_FragColor = texture2D(sTex, vTex);\n" +
        "}\n";

    public void start(final Camera cam, final int camOrientation, final boolean isFront,
                      final int camPreviewW, final int camPreviewH,
                      final SurfaceTexture displaySt, final int displayW, final int displayH,
                      final File outFile, final Runnable onError) {
        this.camera = cam;
        this.prevW = Math.max(1, displayW);
        this.prevH = Math.max(1, displayH);

        // Compute 1:1 center crop factors in portrait display coordinates
        float minSide = Math.min(camPreviewW, camPreviewH);
        float maxSide = Math.max(1f, (float) Math.max(camPreviewW, camPreviewH));
        cropScaleX = 1f;
        cropScaleY = minSide / maxSide;

        glThread = new HandlerThread("SquareCamGL");
        glThread.start();
        glHandler = new Handler(glThread.getLooper());
        glHandler.post(() -> {
            try {
                initGlAndStart(camOrientation, displaySt, outFile);
            } catch (Throwable t) {
                stopAndRelease();
                if (onError != null) onError.run();
            }
        });
    }

    private void initGlAndStart(int camOrientation, SurfaceTexture displaySt, File outFile) throws Exception {
        eglDisplay = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY);
        int[] vers = new int[2];
        if (!EGL14.eglInitialize(eglDisplay, vers, 0, vers, 1)) {
            throw new RuntimeException("eglInitialize failed");
        }
        int[] cfgAttribs = {
            EGL14.EGL_RED_SIZE, 8,
            EGL14.EGL_GREEN_SIZE, 8,
            EGL14.EGL_BLUE_SIZE, 8,
            EGL14.EGL_ALPHA_SIZE, 8,
            EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT,
            EGL_RECORDABLE_ANDROID, 1,
            EGL14.EGL_NONE
        };
        EGLConfig[] cfgs = new EGLConfig[1];
        int[] numCfgs = new int[1];
        if (!EGL14.eglChooseConfig(eglDisplay, cfgAttribs, 0, cfgs, 0, 1, numCfgs, 0) || numCfgs[0] <= 0) {
            throw new RuntimeException("eglChooseConfig failed");
        }
        eglConfig = cfgs[0];
        int[] ctxAttribs = { EGL14.EGL_CONTEXT_CLIENT_VERSION, 2, EGL14.EGL_NONE };
        eglContext = EGL14.eglCreateContext(eglDisplay, eglConfig, EGL14.EGL_NO_CONTEXT, ctxAttribs, 0);

        recorder = new MediaRecorder();
        try {
            recorder.setAudioSource(MediaRecorder.AudioSource.MIC);
            recorder.setVideoSource(MediaRecorder.VideoSource.SURFACE);
            recorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4);
            recorder.setAudioEncoder(MediaRecorder.AudioEncoder.AAC);
            recorder.setAudioSamplingRate(44100);
            recorder.setAudioEncodingBitRate(96000);
            recorder.setVideoEncoder(MediaRecorder.VideoEncoder.H264);
            recorder.setVideoSize(480, 480);
            recorder.setVideoFrameRate(30);
            recorder.setVideoEncodingBitRate(1000000);
            recorder.setOutputFile(outFile.getAbsolutePath());
            recorder.prepare();
        } catch (Exception e) {
            recorder.reset();
            recorder.setAudioSource(MediaRecorder.AudioSource.MIC);
            recorder.setVideoSource(MediaRecorder.VideoSource.SURFACE);
            recorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4);
            recorder.setAudioEncoder(MediaRecorder.AudioEncoder.AAC);
            recorder.setAudioSamplingRate(44100);
            recorder.setAudioEncodingBitRate(96000);
            recorder.setVideoEncoder(MediaRecorder.VideoEncoder.H264);
            recorder.setVideoSize(480, 480);
            recorder.setVideoEncodingBitRate(900000);
            recorder.setOutputFile(outFile.getAbsolutePath());
            recorder.prepare();
        }

        int[] sAttribs = { EGL14.EGL_NONE };
        encSurface = EGL14.eglCreateWindowSurface(eglDisplay, eglConfig, recorder.getSurface(), sAttribs, 0);
        if (displaySt != null) {
            prevSurface = EGL14.eglCreateWindowSurface(eglDisplay, eglConfig, displaySt, sAttribs, 0);
        }

        EGL14.eglMakeCurrent(eglDisplay, encSurface, encSurface, eglContext);
        initShader();

        int[] texs = new int[1];
        GLES20.glGenTextures(1, texs, 0);
        oesTexId = texs[0];
        GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, oesTexId);
        GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR);
        GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR);
        GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE);
        GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE);

        camSt = new SurfaceTexture(oesTexId);
        camSt.setOnFrameAvailableListener(st -> {
            if (running && glHandler != null) {
                glHandler.post(this::drawFrame);
            }
        });

        camera.setDisplayOrientation(90);
        camera.setPreviewTexture(camSt);
        camera.startPreview();
        recorder.start();
        running = true;
    }

    private void drawFrame() {
        if (!running || camSt == null || eglDisplay == EGL14.EGL_NO_DISPLAY) return;
        try {
            EGL14.eglMakeCurrent(eglDisplay, encSurface, encSurface, eglContext);
            camSt.updateTexImage();
            camSt.getTransformMatrix(stMatrix);

            GLES20.glViewport(0, 0, 480, 480);
            renderQuad();
            EGLExt.eglPresentationTimeANDROID(eglDisplay, encSurface, camSt.getTimestamp());
            EGL14.eglSwapBuffers(eglDisplay, encSurface);

            if (prevSurface != EGL14.EGL_NO_SURFACE) {
                EGL14.eglMakeCurrent(eglDisplay, prevSurface, prevSurface, eglContext);
                GLES20.glViewport(0, 0, prevW, prevH);
                renderQuad();
                EGL14.eglSwapBuffers(eglDisplay, prevSurface);
            }
            if (recorder != null) {
                try { maxAmplitude = recorder.getMaxAmplitude(); } catch (Exception ignored) {}
            }
        } catch (Throwable ignored) {}
    }

    private void renderQuad() {
        GLES20.glUseProgram(program);
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0);
        GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, oesTexId);
        GLES20.glUniformMatrix4fv(uStMatrixLoc, 1, false, stMatrix, 0);
        GLES20.glUniform2f(uCropLoc, cropScaleX, cropScaleY);

        quadBuf.position(0);
        GLES20.glEnableVertexAttribArray(aPosLoc);
        GLES20.glVertexAttribPointer(aPosLoc, 2, GLES20.GL_FLOAT, false, 16, quadBuf);
        quadBuf.position(2);
        GLES20.glEnableVertexAttribArray(aTexLoc);
        GLES20.glVertexAttribPointer(aTexLoc, 2, GLES20.GL_FLOAT, false, 16, quadBuf);

        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4);
    }

    private void initShader() {
        quadBuf = ByteBuffer.allocateDirect(QUAD.length * 4).order(ByteOrder.nativeOrder()).asFloatBuffer();
        quadBuf.put(QUAD).position(0);
        int vs = compile(GLES20.GL_VERTEX_SHADER, VS);
        int fs = compile(GLES20.GL_FRAGMENT_SHADER, FS);
        program = GLES20.glCreateProgram();
        GLES20.glAttachShader(program, vs);
        GLES20.glAttachShader(program, fs);
        GLES20.glLinkProgram(program);
        aPosLoc = GLES20.glGetAttribLocation(program, "aPos");
        aTexLoc = GLES20.glGetAttribLocation(program, "aTex");
        uStMatrixLoc = GLES20.glGetUniformLocation(program, "uStMatrix");
        uCropLoc = GLES20.glGetUniformLocation(program, "uCrop");
    }

    private static int compile(int type, String src) {
        int s = GLES20.glCreateShader(type);
        GLES20.glShaderSource(s, src);
        GLES20.glCompileShader(s);
        return s;
    }

    public int getMaxAmplitude() {
        return maxAmplitude;
    }

    public void stopAndRelease() {
        running = false;
        if (recorder != null) {
            try { recorder.stop(); } catch (Exception ignored) {}
            try { recorder.release(); } catch (Exception ignored) {}
            recorder = null;
        }
        if (camera != null) {
            try { camera.stopPreview(); } catch (Exception ignored) {}
            try { camera.release(); } catch (Exception ignored) {}
            camera = null;
        }
        if (glHandler != null) {
            glHandler.post(() -> {
                if (camSt != null) { try { camSt.release(); } catch (Exception ignored) {} camSt = null; }
                if (eglDisplay != EGL14.EGL_NO_DISPLAY) {
                    EGL14.eglMakeCurrent(eglDisplay, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT);
                    if (encSurface != EGL14.EGL_NO_SURFACE) EGL14.eglDestroySurface(eglDisplay, encSurface);
                    if (prevSurface != EGL14.EGL_NO_SURFACE) EGL14.eglDestroySurface(eglDisplay, prevSurface);
                    if (eglContext != EGL14.EGL_NO_CONTEXT) EGL14.eglDestroyContext(eglDisplay, eglContext);
                    EGL14.eglTerminate(eglDisplay);
                }
                encSurface = EGL14.EGL_NO_SURFACE;
                prevSurface = EGL14.EGL_NO_SURFACE;
                eglContext = EGL14.EGL_NO_CONTEXT;
                eglDisplay = EGL14.EGL_NO_DISPLAY;
                if (glThread != null) {
                    if (android.os.Build.VERSION.SDK_INT >= 18) glThread.quitSafely();
                    else glThread.quit();
                    glThread = null;
                }
            });
        }
    }
}
