package com.metrogram.app.model;

import org.json.JSONArray;
import org.json.JSONObject;
import java.util.ArrayList;
import java.util.List;

public class MessageItem {
    public long id;
    public long replyToId;
    public String text = "";
    public String html = "";
    public String sender = "";
    public String userId = "";
    public String time = "";
    public boolean out;
    public boolean read;
    public boolean pending;
    public boolean failed;
    public boolean edited;
    public String miniThumb = "";
    public long ts;
    public String replySender = "";
    public String replyText = "";
    public String mediaType = "";
    public String mediaUrl = "";
    public String stickerUrl = "";
    public String stickerTgsUrl = "";
    public String stickerVideoUrl = "";
    public String audioUrl = "";
    public String videoUrl = "";
    public boolean isVideoNote;
    public boolean isGif;
    public String forwardFrom = "";
    public String fileUrl = "";
    public long albumId = 0;
    public final java.util.List<String> albumUrls = new java.util.ArrayList<>();
    public final java.util.List<Long> albumMsgIds = new java.util.ArrayList<>();
    public boolean uploading;
    public long uploadedBytes;
    public long totalBytes;
    public List<String> reactions = new ArrayList<>();
    public JSONObject pollJson;
    public JSONArray inlineButtons;
}
