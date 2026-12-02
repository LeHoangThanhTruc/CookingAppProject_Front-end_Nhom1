package com.example.cookingapp;

import android.net.Uri;

public class SelectedPostMedia {

    private final Uri uri;
    private final String mediaType;
    private final String mimeType;
    private final String fileName;
    private final long fileSize;

    public SelectedPostMedia(
            Uri uri,
            String mediaType,
            String mimeType,
            String fileName,
            long fileSize
    ) {
        this.uri = uri;
        this.mediaType = mediaType;
        this.mimeType = mimeType;
        this.fileName = fileName;
        this.fileSize = fileSize;
    }

    public Uri getUri() {
        return uri;
    }

    public String getMediaType() {
        return mediaType;
    }

    public String getMimeType() {
        return mimeType;
    }

    public String getFileName() {
        return fileName;
    }

    public long getFileSize() {
        return fileSize;
    }

    public boolean isVideo() {
        return "VIDEO".equals(mediaType);
    }
}
