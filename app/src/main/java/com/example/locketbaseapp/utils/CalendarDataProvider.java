package com.example.locketbaseapp.utils;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import com.example.locketbaseapp.model.DayModel;
import com.example.locketbaseapp.model.MonthModel;

public class CalendarDataProvider {

    public static List<MonthModel> generateMonths(int startYear, int startMonth, int count) {
        List<MonthModel> months = new ArrayList<>();
        Calendar cal = Calendar.getInstance();

        cal.set(startYear, startMonth, 1);

        for (int i = 0; i < count; i++) {

            int year = cal.get(Calendar.YEAR);
            int month = cal.get(Calendar.MONTH);

            int daysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH);

            List<DayModel> days = new ArrayList<>();

            // 🔥 Thứ của ngày 1
            int firstDayOfWeek = cal.get(Calendar.DAY_OF_WEEK);
            // CN = 1 → convert về 0-based
            int offset = firstDayOfWeek - Calendar.SUNDAY;

            // ➕ Thêm ô trống
            for (int j = 0; j < offset; j++) {
                days.add(new DayModel(null, month, year));
            }

            // ➕ Thêm ngày thật
            for (int d = 1; d <= daysInMonth; d++) {
                days.add(new DayModel(d, month, year));
            }

            months.add(new MonthModel(month, year, days));

            cal.add(Calendar.MONTH, 1);
            cal.set(Calendar.DAY_OF_MONTH, 1);
        }

        return months;
    }

}

