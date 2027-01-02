package com.endiq;

import android.content.Context;
import android.util.AttributeSet;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.constraintlayout.widget.ConstraintLayout;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.endiq.anim.animations.Animations;
import app.endiq.turtlelauncher.context.BrandFont;
import app.endiq.turtlelauncher.databinding.ViewLoggerFeatureBinding;
import app.endiq.turtlelauncher.utils.anim.ViewAnimUtils;

import app.endiq.turtlelauncher.Logger;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/** A RecyclerView-backed live log panel for the game's Logger callbacks. */
public class LoggerView extends ConstraintLayout {
    private static final long LOG_PANEL_ANIMATION_MS = 210L;
    private static final int MAX_RAW_LOG_CHARS = 2_000_000;
    private static final int TRIMMED_RAW_LOG_CHARS = 1_500_000;
    private static final int MAX_DISPLAY_LINES = 4_000;

    private Logger.eventLogListener mLogListener;
    private ViewLoggerFeatureBinding binding;
    private final StringBuilder rawLogBuffer = new StringBuilder();
    private final LogLineAdapter logAdapter = new LogLineAdapter();
    private Pattern activeFilter = null;
    private boolean isShowing = false;
    private boolean keepFocusing = true;

    public LoggerView(@NonNull Context context) {
        this(context, null);
    }

    public LoggerView(@NonNull Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    @Override
    public void setVisibility(int visibility) {
        super.setVisibility(visibility);
        if (binding != null) binding.toggleLog.setChecked(visibility == VISIBLE);
    }

    public void toggleViewWithAnim() {
        setVisibilityWithAnim(!isShowing);
    }

    public void setVisibilityWithAnim(boolean visibility) {
        if (isShowing == visibility) return;
        isShowing = visibility;
        ViewAnimUtils.setViewAnim(this,
                visibility ? Animations.BounceInUp : Animations.SlideOutDown,
                LOG_PANEL_ANIMATION_MS,
                () -> setVisibility(VISIBLE),
                () -> setVisibility(visibility ? VISIBLE : GONE));
    }

    /** Force-show the log; closing it through the button triggers the callback. */
    public void forceShow(OnCloseClickListener listener) {
        setVisibilityWithAnim(true);
        binding.cancel.setOnClickListener(v -> listener.onClick());
    }

    private void init() {
        binding = ViewLoggerFeatureBinding.inflate(LayoutInflater.from(getContext()), this, true);
        binding.logView.setLayoutManager(new LinearLayoutManager(getContext()));
        binding.logView.setAdapter(logAdapter);
        binding.logView.setItemAnimator(null);
        binding.logView.setHasFixedSize(false);
        binding.logView.setVisibility(GONE);

        binding.toggleLog.setOnCheckedChangeListener((button, isChecked) -> {
            binding.logView.setVisibility(isChecked ? VISIBLE : GONE);
            if (isChecked) {
                Logger.setLogListener(mLogListener);
            } else {
                logAdapter.clear();
                rawLogBuffer.setLength(0);
                Logger.setLogListener(null);
            }
        });
        binding.toggleLog.setChecked(false);

        binding.shareLog.setOnClickListener(v -> {
            String text = rawLogBuffer.toString();
            if (text.isEmpty()) text = logAdapter.joinedText();
            android.content.Intent shareIntent = new android.content.Intent(android.content.Intent.ACTION_SEND);
            shareIntent.setType("text/plain");
            shareIntent.putExtra(android.content.Intent.EXTRA_TEXT, text);
            android.content.Intent chooser = android.content.Intent.createChooser(shareIntent, "Share log");
            chooser.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK);
            getContext().startActivity(chooser);
        });

        // Accept plain substrings or /regex/ filters. Only rebuild the visible adapter when
        // the filter changes; ordinary game output updates append a single recycled row.
        binding.logFilter.addTextChangedListener(new android.text.TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(android.text.Editable s) {
                String query = s.toString();
                if (query.isEmpty()) {
                    activeFilter = null;
                } else if (query.length() > 2 && query.startsWith("/") && query.endsWith("/")) {
                    try {
                        activeFilter = Pattern.compile(query.substring(1, query.length() - 1), Pattern.CASE_INSENSITIVE);
                    } catch (Exception ignored) {
                        activeFilter = null;
                    }
                } else {
                    activeFilter = Pattern.compile(Pattern.quote(query), Pattern.CASE_INSENSITIVE);
                }
                rerenderFilteredLog();
            }
        });

        binding.cancel.setOnClickListener(view -> setVisibilityWithAnim(false));
        binding.toggleAutoscroll.setOnCheckedChangeListener((button, checked) -> {
            keepFocusing = checked;
            if (checked) scrollToLatest();
        });
        binding.toggleAutoscroll.setChecked(true);

        mLogListener = text -> {
            if (binding.logView.getVisibility() != VISIBLE) return;
            post(() -> {
                rawLogBuffer.append(text).append('\n');
                if (rawLogBuffer.length() > MAX_RAW_LOG_CHARS) {
                    rawLogBuffer.delete(0, rawLogBuffer.length() - TRIMMED_RAW_LOG_CHARS);
                }
                if (activeFilter == null || activeFilter.matcher(text).find()) {
                    logAdapter.append(text);
                    if (keepFocusing) scrollToLatest();
                }
            });
        };
    }

    private void scrollToLatest() {
        int lastPosition = logAdapter.getItemCount() - 1;
        if (lastPosition >= 0) binding.logView.scrollToPosition(lastPosition);
    }

    /** Rebuild the filtered list only when the user changes the query. */
    private void rerenderFilteredLog() {
        String[] lines = rawLogBuffer.toString().split("\n", -1);
        List<String> matchingLines = new ArrayList<>();
        for (String line : lines) {
            if (!line.isEmpty() && (activeFilter == null || activeFilter.matcher(line).find())) {
                matchingLines.add(line);
            }
        }
        logAdapter.replace(matchingLines);
        if (keepFocusing) scrollToLatest();
    }

    public ViewLoggerFeatureBinding getBinding() {
        return binding;
    }

    public interface OnCloseClickListener {
        void onClick();
    }

    private final class LogLineAdapter extends RecyclerView.Adapter<LogLineAdapter.LineHolder> {
        private final List<String> lines = new ArrayList<>();

        @NonNull
        @Override
        public LineHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            TextView line = new TextView(parent.getContext());
            line.setLayoutParams(new RecyclerView.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            line.setTextColor(0xFFFFFFFF);
            line.setTextSize(12);
            line.setTextIsSelectable(true);
            line.setPadding(0, 1, 0, 1);
            line.setTypeface(BrandFont.typeface(parent.getContext()));
            return new LineHolder(line);
        }

        @Override
        public void onBindViewHolder(@NonNull LineHolder holder, int position) {
            holder.text.setText(lines.get(position));
        }

        @Override
        public int getItemCount() {
            return lines.size();
        }

        void append(String line) {
            lines.add(line);
            int position = lines.size() - 1;
            notifyItemInserted(position);
            int excess = lines.size() - MAX_DISPLAY_LINES;
            if (excess > 0) {
                lines.subList(0, excess).clear();
                notifyItemRangeRemoved(0, excess);
            }
        }

        void replace(List<String> replacement) {
            lines.clear();
            int start = Math.max(0, replacement.size() - MAX_DISPLAY_LINES);
            lines.addAll(replacement.subList(start, replacement.size()));
            notifyDataSetChanged();
        }

        void clear() {
            int count = lines.size();
            lines.clear();
            if (count > 0) notifyItemRangeRemoved(0, count);
        }

        String joinedText() {
            return android.text.TextUtils.join("\n", lines);
        }

        final class LineHolder extends RecyclerView.ViewHolder {
            final TextView text;

            LineHolder(TextView text) {
                super(text);
                this.text = text;
            }
        }
    }
}
