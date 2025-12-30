package com.example.locketbaseapp.widget;

import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.widget.RemoteViews;
import android.widget.RemoteViewsService;
import com.example.locketbaseapp.R;
import java.io.File;
import java.util.ArrayList;
import java.util.List;

public class PhotoWidgetService extends RemoteViewsService {
    @Override
    public RemoteViewsFactory onGetViewFactory(Intent intent) {
        return new PhotoWidgetItemFactory(this.getApplicationContext());
    }

    class PhotoWidgetItemFactory implements RemoteViewsFactory {
        private Context context;
        private List<WidgetData> dataList = new ArrayList<>();

        // Mock list if null
        private final int[] DUMMY_IMAGES = {R.drawable.img_intro_1, R.drawable.img_intro_2};

        public PhotoWidgetItemFactory(Context context) { this.context = context; }

        @Override
        public void onCreate() { dataList = WidgetStorage.getData(context); }

        @Override
        public void onDataSetChanged() {
            dataList = WidgetStorage.getData(context);
        }

        @Override
        public void onDestroy() { dataList.clear(); }

        @Override
        public int getCount() {
            return dataList.isEmpty() ? DUMMY_IMAGES.length : dataList.size();
        }

        @Override
        public RemoteViews getViewAt(int position) {
            RemoteViews views = new RemoteViews(context.getPackageName(), R.layout.widget_item);

            // Mock pictures
            if (dataList.isEmpty()) {
                views.setImageViewResource(R.id.imgPost, DUMMY_IMAGES[position % DUMMY_IMAGES.length]);
                views.setImageViewResource(R.id.imgAvatar, R.drawable.ic_person_circle);

                Intent fillInIntent = new Intent();
                views.setOnClickFillInIntent(R.id.imgPost, fillInIntent);
                return views;
            }

            // Widget Img List
            WidgetData item = dataList.get(position);

            if (item.postImagePath != null) {
                Bitmap postBitmap = BitmapFactory.decodeFile(item.postImagePath);
                if (postBitmap != null) {
                    views.setImageViewBitmap(R.id.imgPost, postBitmap);
                }
            }


            if (item.avatarPath != null) {
                Bitmap avatarBitmap = BitmapFactory.decodeFile(item.avatarPath);
                if (avatarBitmap != null) {
                    views.setImageViewBitmap(R.id.imgAvatar, avatarBitmap);
                } else {
                    views.setImageViewResource(R.id.imgAvatar, R.drawable.ic_person_circle);
                }
            } else {
                views.setImageViewResource(R.id.imgAvatar, R.drawable.ic_person_circle);
            }

            // Click to app activity
            Intent fillInIntent = new Intent();
            fillInIntent.putExtra("target_post_id", item.postId);
            views.setOnClickFillInIntent(R.id.imgPost, fillInIntent);

            return views;
        }

        @Override public RemoteViews getLoadingView() { return null; }
        @Override public int getViewTypeCount() { return 1; }
        @Override public long getItemId(int position) { return position; }
        @Override public boolean hasStableIds() { return true; }
    }
}