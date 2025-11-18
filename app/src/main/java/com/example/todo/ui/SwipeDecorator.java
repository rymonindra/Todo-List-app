package com.example.todo.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.view.View;

import androidx.annotation.ColorInt;
import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.drawable.DrawableCompat;
import androidx.recyclerview.widget.ItemTouchHelper;
import androidx.recyclerview.widget.RecyclerView;

public class SwipeDecorator extends ItemTouchHelper.SimpleCallback {

    public interface Callbacks {
        boolean onMove(int from, int to);
        void onSwiped(int adapterPosition, boolean toRight);
    }

    private final Context ctx;
    private final Callbacks cb;
    private final boolean allowDrag;
    @ColorInt private final int rightColor;
    private final Drawable rightIcon;
    @ColorInt private final int leftColor;
    private final Drawable leftIcon;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

    public static ItemTouchHelper attach(RecyclerView rv, boolean allowDrag, Callbacks cb,
                                         @ColorInt int rightColor, Drawable rightIcon,
                                         @ColorInt int leftColor, Drawable leftIcon) {
        SwipeDecorator dec = new SwipeDecorator(rv.getContext(), allowDrag, cb, rightColor, rightIcon, leftColor, leftIcon);
        ItemTouchHelper ith = new ItemTouchHelper(dec);
        ith.attachToRecyclerView(rv);
        return ith;
    }

    private SwipeDecorator(Context ctx, boolean allowDrag, Callbacks cb,
                           int rightColor, Drawable rightIcon, int leftColor, Drawable leftIcon) {
        super(allowDrag ? (ItemTouchHelper.UP | ItemTouchHelper.DOWN) : 0,
                ItemTouchHelper.LEFT | ItemTouchHelper.RIGHT);
        this.ctx = ctx;
        this.cb = cb;
        this.allowDrag = allowDrag;
        this.rightColor = rightColor;
        this.rightIcon = rightIcon != null ? tint(rightIcon, android.R.color.white) : null;
        this.leftColor = leftColor;
        this.leftIcon = leftIcon != null ? tint(leftIcon, android.R.color.white) : null;
    }

    @Override public boolean isLongPressDragEnabled() { return allowDrag; }

    @Override public boolean onMove(@NonNull RecyclerView rv, @NonNull RecyclerView.ViewHolder vh,
                                    @NonNull RecyclerView.ViewHolder target) {
        return cb.onMove(vh.getBindingAdapterPosition(), target.getBindingAdapterPosition());
    }

    @Override public void onSwiped(@NonNull RecyclerView.ViewHolder vh, int direction) {
        cb.onSwiped(vh.getBindingAdapterPosition(), direction == ItemTouchHelper.RIGHT);
    }

    @Override
    public void onChildDraw(@NonNull Canvas c, @NonNull RecyclerView rv, @NonNull RecyclerView.ViewHolder vh,
                            float dX, float dY, int actionState, boolean isCurrentlyActive) {
        View item = vh.itemView;
        float h = item.getBottom() - item.getTop();
        float corner = dp(8);
        int iconMargin = (int) dp(16);
        int iconSize = (int) dp(24);

        if (dX > 0) {
            paint.setColor(rightColor);
            RectF bg = new RectF(item.getLeft(), item.getTop(), item.getLeft() + dX, item.getBottom());
            c.drawRoundRect(bg, corner, corner, paint);
            if (rightIcon != null) {
                int cx = item.getLeft() + iconMargin;
                int cy = item.getTop() + Math.round((h - iconSize) / 2f);
                rightIcon.setBounds(cx, cy, cx + iconSize, cy + iconSize);
                rightIcon.draw(c);
            }
        } else if (dX < 0) {
            paint.setColor(leftColor);
            RectF bg = new RectF(item.getRight() + dX, item.getTop(), item.getRight(), item.getBottom());
            c.drawRoundRect(bg, corner, corner, paint);
            if (leftIcon != null) {
                int cx = item.getRight() - iconMargin - iconSize;
                int cy = item.getTop() + Math.round((h - iconSize) / 2f);
                leftIcon.setBounds(cx, cy, cx + iconSize, cy + iconSize);
                leftIcon.draw(c);
            }
        }

        float alpha = 1f - Math.min(1f, Math.abs(dX) / item.getWidth());
        item.setAlpha(0.5f + 0.5f * alpha);

        super.onChildDraw(c, rv, vh, dX, dY, actionState, isCurrentlyActive);
    }

    private Drawable tint(Drawable d, int colorRes) {
        Drawable wr = d.mutate();
        DrawableCompat.setTint(wr, ContextCompat.getColor(ctx, colorRes));
        return wr;
    }
    private float dp(int v) { return v * ctx.getResources().getDisplayMetrics().density; }
}