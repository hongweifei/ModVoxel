package dev.modvoxel.android.ui;

import dev.modvoxel.android.client.GameRenderer;

import android.content.Context;
import android.opengl.GLSurfaceView;
import android.view.SurfaceHolder;

/** {@code GLSurfaceView} 配置为 OpenGL ES 3.0 上下文，并在暂停时保留上下文。 */
public final class GameSurfaceView extends GLSurfaceView {

    private final GameRenderer renderer;
    private float bufferScale = 1.0f;

    public GameSurfaceView(Context context, GameRenderer renderer) {
        super(context);
        this.renderer = renderer;
        setEGLContextClientVersion(3);
        setEGLConfigChooser(8, 8, 8, 8, 24, 0);
        setPreserveEGLContextOnPause(true);
        setRenderer(renderer);
        setRenderMode(RENDERMODE_CONTINUOUSLY);
        setFocusableInTouchMode(true);
        setKeepScreenOn(true);
    }

    /**
     * 请求较低分辨率的 SurfaceView 缓冲区 SurfaceFlinger 缩放至完整视图。当质量缩放处于活动状态时，这可以避免额外的全界面离屏 FBO blit。
     */
    public void setBufferScale(float scale) {
        if (!Float.isFinite(scale) || scale <= 0.0f || scale > 1.0f) {
            throw new IllegalArgumentException("bufferScale must be finite and in (0, 1], got " + scale);
        }
        if (Math.abs(bufferScale - scale) < 0.001f) {
            return;
        }
        bufferScale = scale;
        applyBufferSize();
    }

    private void applyBufferSize() {
        int viewWidth = getWidth();
        int viewHeight = getHeight();
        if (viewWidth <= 0 || viewHeight <= 0) {
            return;
        }
        SurfaceHolder holder = getHolder();
        if (bufferScale < 0.999f) {
            int bufferWidth = Math.max(1, Math.round(viewWidth * bufferScale));
            int bufferHeight = Math.max(1, Math.round(viewHeight * bufferScale));
            holder.setFixedSize(bufferWidth, bufferHeight);
        } else {
            holder.setSizeFromLayout();
        }
    }

    @Override
    protected void onSizeChanged(int width, int height, int oldWidth, int oldHeight) {
        super.onSizeChanged(width, height, oldWidth, oldHeight);
        if (width != oldWidth || height != oldHeight) {
            applyBufferSize();
        }
    }

    @Override
    public void surfaceDestroyed(SurfaceHolder holder) {
        renderer.onSurfaceDestroyed();
        super.surfaceDestroyed(holder);
    }
}
