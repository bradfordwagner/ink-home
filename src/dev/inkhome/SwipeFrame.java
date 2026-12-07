package dev.inkhome;

import android.content.Context;
import android.view.MotionEvent;
import android.view.ViewConfiguration;
import android.widget.FrameLayout;

/**
 * Holds one page of a section and turns a sideways swipe into "next page" or
 * "previous page". Taps still reach the tiles inside; once a finger has moved
 * clearly sideways the swipe takes over, and the tile it started on is let go.
 */
final class SwipeFrame extends FrameLayout {

    interface Listener {
        /** +1 for the next page (swiped left), -1 for the previous. */
        void onSwipe(int direction);
    }

    private final int slop;
    private Listener listener;
    private float downX, downY;
    private boolean swiping;

    SwipeFrame(Context c) {
        super(c);
        slop = ViewConfiguration.get(c).getScaledTouchSlop();
    }

    void setListener(Listener l) {
        listener = l;
    }

    @Override
    public boolean onInterceptTouchEvent(MotionEvent e) {
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downX = e.getX();
                downY = e.getY();
                swiping = false;
                return false;
            case MotionEvent.ACTION_MOVE:
                float dx = e.getX() - downX, dy = e.getY() - downY;
                if (Math.abs(dx) > slop * 2 && Math.abs(dx) > Math.abs(dy) * 1.5f) {
                    swiping = true;
                    return true; // take it from the tile
                }
                return false;
            default:
                return false;
        }
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                // a touch on empty space between tiles: follow it too
                downX = e.getX();
                downY = e.getY();
                swiping = false;
                return true;
            case MotionEvent.ACTION_UP:
                float dx = e.getX() - downX, dy = e.getY() - downY;
                if (listener != null && Math.abs(dx) > slop * 3 && Math.abs(dx) > Math.abs(dy)) {
                    listener.onSwipe(dx < 0 ? 1 : -1);
                }
                swiping = false;
                return true;
            case MotionEvent.ACTION_CANCEL:
                swiping = false;
                return true;
            default:
                return true;
        }
    }
}
