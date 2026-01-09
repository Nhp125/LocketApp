package com.example.locketbaseapp.model;

import java.util.Calendar;

public class DayModel {
    public Integer day; // NULL = ô trống
    public boolean hasImage;
    public String imageUrl;
    public String postId; // Post document ID for navigation
    public int month; // 0-indexed (January = 0)
    public int year;

    public DayModel(Integer day) {
        this.day = day;
    }
    
    public DayModel(Integer day, int month, int year) {
        this.day = day;
        this.month = month;
        this.year = year;
    }

    public boolean isEmpty() {
        return day == null;
    }
    
    public boolean isToday() {
        if (day == null) return false;
        Calendar now = Calendar.getInstance();
        return day == now.get(Calendar.DAY_OF_MONTH) 
            && month == now.get(Calendar.MONTH) 
            && year == now.get(Calendar.YEAR);
    }
    
    public boolean isFuture() {
        if (day == null) return false;
        Calendar now = Calendar.getInstance();
        Calendar dayDate = Calendar.getInstance();
        dayDate.set(year, month, day, 0, 0, 0);
        dayDate.set(Calendar.MILLISECOND, 0);
        now.set(Calendar.HOUR_OF_DAY, 0);
        now.set(Calendar.MINUTE, 0);
        now.set(Calendar.SECOND, 0);
        now.set(Calendar.MILLISECOND, 0);
        return dayDate.after(now);
    }
}

