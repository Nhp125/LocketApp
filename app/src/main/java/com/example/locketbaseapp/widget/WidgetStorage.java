package com.example.locketbaseapp.widget;

import android.content.Context;
import android.content.SharedPreferences;
import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import java.util.ArrayList;
import java.util.List;

public class WidgetStorage {
    private static final String PREF_NAME = "locket_widget_prefs";
    private static final String KEY_DATA = "widget_data_list";

    public static void saveData(Context context, List<WidgetData> data) {
        SharedPreferences prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
        String json = new Gson().toJson(data);
        prefs.edit().putString(KEY_DATA, json).apply();
    }

    public static List<WidgetData> getData(Context context) {
        SharedPreferences prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
        String json = prefs.getString(KEY_DATA, null);
        if (json == null) return new ArrayList<>();
        try {
            return new Gson().fromJson(json, new TypeToken<List<WidgetData>>(){}.getType());
        } catch (Exception e) {
            return new ArrayList<>();
        }
    }

    public static void clear(Context context) {
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE).edit().clear().apply();
    }
}