package com.example.locketbaseapp.ui.common;

import android.content.Context;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration; // Cần thêm cái này

import androidx.coordinatorlayout.widget.CoordinatorLayout;
import com.google.android.material.floatingactionbutton.FloatingActionButton; // Hoặc View

public class DraggableFABBehavior extends CoordinatorLayout.Behavior<View> {

    private float dX, dY;
    private float startX, startY; // Để lưu vị trí bắt đầu chạm
    private boolean isDragging = false;
    private int touchSlop; // Ngưỡng rung tay để phân biệt click và drag

    public DraggableFABBehavior() {
        super();
    }

    public DraggableFABBehavior(Context context, AttributeSet attrs) {
        super(context, attrs);
        // Lấy ngưỡng rung tay mặc định của hệ thống
        touchSlop = ViewConfiguration.get(context).getScaledTouchSlop();
    }

    @Override
    public boolean onInterceptTouchEvent(CoordinatorLayout parent, View child, MotionEvent ev) {
        // Chỉ chặn sự kiện nếu người dùng chạm ĐÚNG vào nút FAB
        switch (ev.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                // Kiểm tra xem điểm chạm có nằm trong FAB không
                if (parent.isPointInChildBounds(child, (int) ev.getX(), (int) ev.getY())) {
                    startX = ev.getRawX();
                    startY = ev.getRawY();
                    dX = child.getX() - ev.getRawX();
                    dY = child.getY() - ev.getRawY();
                    isDragging = false;
                    return true; // Chặn sự kiện để xử lý trong onTouchEvent
                }
                return false; // Không chạm vào FAB thì bỏ qua

            case MotionEvent.ACTION_MOVE:
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                // Nếu đang drag thì tiếp tục chặn
                return isDragging;
        }
        return false;
    }

    @Override
    public boolean onTouchEvent(CoordinatorLayout parent, View child, MotionEvent ev) {
        switch (ev.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                return true;

            case MotionEvent.ACTION_MOVE:
                float rawX = ev.getRawX();
                float rawY = ev.getRawY();

                // Tính toán khoảng cách đã di chuyển
                float diffX = Math.abs(rawX - startX);
                float diffY = Math.abs(rawY - startY);

                // Nếu di chuyển vượt quá ngưỡng rung tay (touchSlop) thì mới tính là Drag
                if (!isDragging && (diffX > touchSlop || diffY > touchSlop)) {
                    isDragging = true;
                }

                if (isDragging) {
                    float newX = ev.getRawX() + dX;
                    float newY = ev.getRawY() + dY;

                    // Giới hạn trong màn hình
                    newX = Math.max(0, Math.min(newX, parent.getWidth() - child.getWidth()));
                    newY = Math.max(0, Math.min(newY, parent.getHeight() - child.getHeight()));

                    child.setX(newX);
                    child.setY(newY);
                }
                return true;

            case MotionEvent.ACTION_UP:
                if (isDragging) {
                    // Nếu là kéo thả -> Hít vào cạnh
                    snapToEdge(parent, child);
                } else {
                    // Nếu KHÔNG phải kéo thả -> Đây là CLICK -> Kích hoạt onClick
                    child.performClick();
                }
                isDragging = false;
                return true;
        }
        return false;
    }

    private void snapToEdge(CoordinatorLayout parent, View child) {
        float midX = parent.getWidth() / 2f;
        float targetX = (child.getX() < midX) ? 0 : parent.getWidth() - child.getWidth();
        child.animate()
                .x(targetX)
                .setDuration(180)
                .start();
    }
}