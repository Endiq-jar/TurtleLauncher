package app.endiq.turtlelauncher.utils.anim;

import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import androidx.recyclerview.widget.SimpleItemAnimator;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * RecyclerView item animator used by every list in the launcher.
 *
 * <ul>
 *   <li>add - drops in from above with a small overshoot and squash/stretch,</li>
 *   <li>remove - tips sideways and fades, alternating direction per position,</li>
 *   <li>move - glides to its new slot with decelerate easing,</li>
 *   <li>change - cross-fades the old and new content with a tiny scale pop.</li>
 * </ul>
 *
 * All work is view-property animation (alpha/translation/scale/rotation), so it is
 * GPU-composited. It obeys {@link TurtleTransitions#isEnabled()} because
 * {@link TurtleTransitions#installMotion} simply removes the animator when motion is off.
 */
public class TurtleItemAnimator extends SimpleItemAnimator {

    private static final class MoveInfo {
        final RecyclerView.ViewHolder holder;
        final int fromX;
        final int fromY;
        final int toX;
        final int toY;

        MoveInfo(RecyclerView.ViewHolder holder, int fromX, int fromY, int toX, int toY) {
            this.holder = holder;
            this.fromX = fromX;
            this.fromY = fromY;
            this.toX = toX;
            this.toY = toY;
        }
    }

    private static final class ChangeInfo {
        final RecyclerView.ViewHolder oldHolder;
        final RecyclerView.ViewHolder newHolder;
        final int fromX;
        final int fromY;
        final int toX;
        final int toY;

        ChangeInfo(RecyclerView.ViewHolder oldHolder, RecyclerView.ViewHolder newHolder,
                   int fromX, int fromY, int toX, int toY) {
            this.oldHolder = oldHolder;
            this.newHolder = newHolder;
            this.fromX = fromX;
            this.fromY = fromY;
            this.toX = toX;
            this.toY = toY;
        }
    }

    private final List<RecyclerView.ViewHolder> pendingAdds = new ArrayList<>();
    private final List<RecyclerView.ViewHolder> pendingRemoves = new ArrayList<>();
    private final List<MoveInfo> pendingMoves = new ArrayList<>();
    private final List<ChangeInfo> pendingChanges = new ArrayList<>();

    /** Holder -> the dispatch call that must run when its animation ends/cancels. */
    private final Map<RecyclerView.ViewHolder, Runnable> running = new LinkedHashMap<>();

    public TurtleItemAnimator() {
        setAddDuration(280L);
        setRemoveDuration(230L);
        setMoveDuration(260L);
        setChangeDuration(240L);
        setSupportsChangeAnimations(true);
    }

    @Override
    public boolean animateAdd(@NonNull RecyclerView.ViewHolder holder) {
        reset(holder);
        View v = holder.itemView;
        v.setAlpha(0f);
        v.setTranslationY(-dp(v, 22f));
        v.setScaleX(0.9f);
        v.setScaleY(0.9f);
        pendingAdds.add(holder);
        return true;
    }

    @Override
    public boolean animateRemove(@NonNull RecyclerView.ViewHolder holder) {
        reset(holder);
        pendingRemoves.add(holder);
        return true;
    }

    @Override
    public boolean animateMove(@NonNull RecyclerView.ViewHolder holder, int fromX, int fromY, int toX, int toY) {
        reset(holder);
        View v = holder.itemView;
        // Pre-translate the view back to where it was, then glide to zero.
        v.setTranslationX(fromX - toX + v.getTranslationX());
        v.setTranslationY(fromY - toY + v.getTranslationY());
        pendingMoves.add(new MoveInfo(holder, fromX, fromY, toX, toY));
        return true;
    }

    @Override
    public boolean animateChange(@NonNull RecyclerView.ViewHolder oldHolder, @NonNull RecyclerView.ViewHolder newHolder,
                                 int fromX, int fromY, int toX, int toY) {
        if (oldHolder == newHolder) {
            return animateMove(oldHolder, fromX, fromY, toX, toY);
        }
        reset(oldHolder);
        reset(newHolder);
        oldHolder.itemView.setAlpha(1f);
        oldHolder.itemView.setTranslationX(fromX - toX);
        oldHolder.itemView.setTranslationY(fromY - toY);
        newHolder.itemView.setAlpha(0f);
        newHolder.itemView.setScaleX(0.96f);
        newHolder.itemView.setScaleY(0.96f);
        pendingChanges.add(new ChangeInfo(oldHolder, newHolder, fromX, fromY, toX, toY));
        return true;
    }

    @Override
    public void runPendingAnimations() {
        if (pendingAdds.isEmpty() && pendingRemoves.isEmpty()
                && pendingMoves.isEmpty() && pendingChanges.isEmpty()) {
            return;
        }

        List<MoveInfo> moves = new ArrayList<>(pendingMoves);
        pendingMoves.clear();
        List<RecyclerView.ViewHolder> removes = new ArrayList<>(pendingRemoves);
        pendingRemoves.clear();
        List<RecyclerView.ViewHolder> adds = new ArrayList<>(pendingAdds);
        pendingAdds.clear();
        List<ChangeInfo> changes = new ArrayList<>(pendingChanges);
        pendingChanges.clear();

        for (int i = 0; i < moves.size(); i++) {
            startMove(moves.get(i), i * 12L);
        }
        for (int i = 0; i < removes.size(); i++) {
            startRemove(removes.get(i), 20L + i * 18L);
        }
        for (int i = 0; i < adds.size(); i++) {
            startAdd(adds.get(i), 60L + i * 22L);
        }
        for (int i = 0; i < changes.size(); i++) {
            startChange(changes.get(i), 80L + i * 20L);
        }

        if (running.isEmpty()) {
            dispatchAnimationsFinished();
        }
    }

    private void startAdd(RecyclerView.ViewHolder holder, long delay) {
        View v = holder.itemView;
        track(holder, () -> dispatchAddFinished(holder));
        v.animate()
                .alpha(1f)
                .translationY(0f)
                .scaleX(1f)
                .scaleY(1f)
                .setStartDelay(delay)
                .setDuration(getAddDuration())
                .setInterpolator(new OvershootInterpolator(1.15f))
                .withEndAction(() -> finish(holder, () -> dispatchAddFinished(holder)))
                .start();
    }

    private void startRemove(RecyclerView.ViewHolder holder, long delay) {
        View v = holder.itemView;
        float direction = holder.getBindingAdapterPosition() % 2 == 0 ? 1f : -1f;
        track(holder, () -> dispatchRemoveFinished(holder));
        v.animate()
                .alpha(0f)
                .translationX(direction * dp(v, 26f))
                .rotation(direction * 5f)
                .scaleX(0.92f)
                .scaleY(0.92f)
                .setStartDelay(delay)
                .setDuration(getRemoveDuration())
                .setInterpolator(new DecelerateInterpolator())
                .withEndAction(() -> finish(holder, () -> dispatchRemoveFinished(holder)))
                .start();
    }

    private void startMove(MoveInfo info, long delay) {
        RecyclerView.ViewHolder holder = info.holder;
        View v = holder.itemView;
        track(holder, () -> dispatchMoveFinished(holder));
        v.animate()
                .translationX(0f)
                .translationY(0f)
                .setStartDelay(delay)
                .setDuration(getMoveDuration())
                .setInterpolator(new DecelerateInterpolator(1.6f))
                .withEndAction(() -> finish(holder, () -> dispatchMoveFinished(holder)))
                .start();
    }

    private void startChange(ChangeInfo info, long delay) {
        RecyclerView.ViewHolder oldHolder = info.oldHolder;
        RecyclerView.ViewHolder newHolder = info.newHolder;
        View oldView = oldHolder.itemView;
        View newView = newHolder.itemView;
        track(oldHolder, () -> dispatchChangeFinished(oldHolder, true));
        track(newHolder, () -> dispatchChangeFinished(newHolder, false));
        oldView.animate()
                .alpha(0f)
                .translationX(oldView.getTranslationX() + dp(oldView, 12f))
                .translationY(oldView.getTranslationY() - dp(oldView, 8f))
                .scaleX(0.94f)
                .scaleY(0.94f)
                .setStartDelay(delay)
                .setDuration(getChangeDuration())
                .setInterpolator(new DecelerateInterpolator())
                .withEndAction(() -> finish(oldHolder, () -> dispatchChangeFinished(oldHolder, true)))
                .start();
        newView.animate()
                .alpha(1f)
                .translationX(0f)
                .translationY(0f)
                .scaleX(1f)
                .scaleY(1f)
                .setStartDelay(delay + 30L)
                .setDuration(getChangeDuration())
                .setInterpolator(new OvershootInterpolator(1.08f))
                .withEndAction(() -> finish(newHolder, () -> dispatchChangeFinished(newHolder, false)))
                .start();
    }

    private void track(RecyclerView.ViewHolder holder, Runnable dispatch) {
        running.put(holder, dispatch);
    }

    private void finish(RecyclerView.ViewHolder holder, Runnable dispatch) {
        if (running.remove(holder) != null) {
            reset(holder);
            dispatch.run();
            if (running.isEmpty()) {
                dispatchAnimationsFinished();
            }
        }
    }

    @Override
    public void endAnimation(@NonNull RecyclerView.ViewHolder holder) {
        holder.itemView.animate().cancel();
        Runnable dispatch = running.remove(holder);
        reset(holder);
        if (dispatch != null) {
            dispatch.run();
        }
        if (running.isEmpty()) {
            dispatchAnimationsFinished();
        }
    }

    @Override
    public void endAnimations() {
        List<RecyclerView.ViewHolder> pendingAddHolders = new ArrayList<>(pendingAdds);
        List<RecyclerView.ViewHolder> pendingRemoveHolders = new ArrayList<>(pendingRemoves);
        List<RecyclerView.ViewHolder> pendingMoveHolders = new ArrayList<>();
        for (MoveInfo info : pendingMoves) {
            pendingMoveHolders.add(info.holder);
        }
        List<ChangeInfo> pendingChangesSnapshot = new ArrayList<>(pendingChanges);
        pendingAdds.clear();
        pendingRemoves.clear();
        pendingMoves.clear();
        pendingChanges.clear();

        for (RecyclerView.ViewHolder holder : pendingAddHolders) {
            reset(holder);
            dispatchAddFinished(holder);
        }
        for (RecyclerView.ViewHolder holder : pendingRemoveHolders) {
            reset(holder);
            dispatchRemoveFinished(holder);
        }
        for (RecyclerView.ViewHolder holder : pendingMoveHolders) {
            reset(holder);
            dispatchMoveFinished(holder);
        }
        for (ChangeInfo info : pendingChangesSnapshot) {
            reset(info.oldHolder);
            dispatchChangeFinished(info.oldHolder, true);
            reset(info.newHolder);
            dispatchChangeFinished(info.newHolder, false);
        }

        // Snapshot: dispatch callbacks can re-enter.
        Map<RecyclerView.ViewHolder, Runnable> active = new LinkedHashMap<>(running);
        running.clear();
        for (Map.Entry<RecyclerView.ViewHolder, Runnable> entry : active.entrySet()) {
            entry.getKey().itemView.animate().cancel();
            reset(entry.getKey());
            entry.getValue().run();
        }
        dispatchAnimationsFinished();
    }

    @Override
    public boolean isRunning() {
        return !running.isEmpty()
                || !pendingAdds.isEmpty() || !pendingRemoves.isEmpty()
                || !pendingMoves.isEmpty() || !pendingChanges.isEmpty();
    }

    private void reset(RecyclerView.ViewHolder holder) {
        View v = holder.itemView;
        v.setAlpha(1f);
        v.setTranslationX(0f);
        v.setTranslationY(0f);
        v.setScaleX(1f);
        v.setScaleY(1f);
        v.setRotation(0f);
    }

    private float dp(View view, float value) {
        return value * view.getResources().getDisplayMetrics().density;
    }
}
