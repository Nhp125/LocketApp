package com.example.locketbaseapp.model;

public class DayModel {
    public Integer day; // NULL = ô trống
    public boolean hasImage;
    public String imageUrl;
    public String postId; // Post document ID for navigation

    public DayModel(Integer day) {
        this.day = day;
    }

    public boolean isEmpty() {
        return day == null;
    }
}

