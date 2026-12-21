package dev.modvoxel.android.ui;

import android.app.Activity;
import android.graphics.Color;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.TextView;

import dev.modvoxel.android.R;
import dev.modvoxel.android.client.GameRenderer;
import dev.modvoxel.android.input.TouchControls;
import dev.modvoxel.android.log.AndroidModLogFactory;
import dev.modvoxel.android.text.AndroidTextInputBridge;

/**
 * 构建并拥有活动的视图层次结构：SurfaceView、触摸覆盖、加载标签、隐藏的单像素 IME 编辑器和完整的界面错误视图。
 */
public final class GameHostViews {

    private final FrameLayout root;
    private final GameSurfaceView surfaceView;
    private final TouchOverlayView overlayView;
    private final TextView loadingView;
    private final TextView errorView;

    public GameHostViews(
            Activity activity,
            GameRenderer renderer,
            TouchControls touchControls,
            AndroidTextInputBridge.ImeEditText hiddenEditor) {
        root = new FrameLayout(activity);
        root.setBackgroundColor(Color.BLACK);
        surfaceView = new GameSurfaceView(activity, renderer);
        overlayView = new TouchOverlayView(activity, touchControls, renderer);
        loadingView = createLoadingView(activity);
        errorView = createErrorView(activity);
        root.addView(surfaceView, matchParent());
        root.addView(overlayView, matchParent());
        root.addView(loadingView, matchParent());
        root.addView(hiddenEditor, new FrameLayout.LayoutParams(
                1, 1, Gravity.TOP | Gravity.START));
        root.addView(errorView, matchParent());
    }

    private static FrameLayout.LayoutParams matchParent() {
        return new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT);
    }

    private static TextView createLoadingView(Activity activity) {
        TextView view = new TextView(activity);
        view.setGravity(Gravity.CENTER);
        view.setTextColor(Color.WHITE);
        view.setTextSize(18.0f);
        view.setBackgroundColor(Color.argb(255, 12, 14, 18));
        view.setText(R.string.loading_label);
        view.setClickable(true);
        return view;
    }

    private static TextView createErrorView(Activity activity) {
        TextView view = new TextView(activity);
        view.setGravity(Gravity.CENTER);
        view.setTextColor(Color.WHITE);
        view.setTextSize(18.0f);
        view.setBackgroundColor(Color.argb(230, 20, 10, 10));
        float padding = 24.0f * activity.getResources().getDisplayMetrics().density;
        view.setPadding((int) padding, (int) padding, (int) padding, (int) padding);
        view.setVisibility(View.GONE);
        return view;
    }

    public FrameLayout root() {
        return root;
    }

    public GameSurfaceView surfaceView() {
        return surfaceView;
    }

    public TouchOverlayView overlayView() {
        return overlayView;
    }

    public int rootWidth() {
        return root.getWidth();
    }

    public int rootHeight() {
        return root.getHeight();
    }

    public void hideLoading() {
        loadingView.setVisibility(View.GONE);
    }

    public void showError(String message) {
        loadingView.setVisibility(View.GONE);
        errorView.setText(root.getContext().getString(
                R.string.error_message, message, AndroidModLogFactory.TAG));
        errorView.setClickable(true);
        errorView.setVisibility(View.VISIBLE);
        overlayView.setVisibility(View.INVISIBLE);
    }

    public void invalidateOverlay() {
        overlayView.postInvalidate();
    }
}
