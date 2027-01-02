package app.endiq.turtlelauncher.multirt;

import android.content.Context;
import android.graphics.Color;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import app.endiq.turtlelauncher.Architecture;
import app.endiq.turtlelauncher.R;
import app.endiq.turtlelauncher.Tools;
import app.endiq.turtlelauncher.ui.dialog.SelectRuntimeDialog;
import app.endiq.turtlelauncher.utils.runtime.RuntimeSelectedListener;

import java.util.List;
import java.util.Objects;

/**
 * Runtime picker list used by SelectRuntimeDialog. Ported from the source
 * RTRecyclerViewAdapter select mode; the dest edit-mode adapter
 * (RTRecyclerViewAdapter for MultiRTConfigDialog) is unchanged.
 */
public class RuntimeSelectAdapter extends RecyclerView.Adapter<RuntimeSelectAdapter.SelectViewHolder> {
    private final List<Runtime> mData;
    private final RuntimeSelectedListener mSelectedListener;
    private final SelectRuntimeDialog mDialog;

    public RuntimeSelectAdapter(List<Runtime> data, RuntimeSelectedListener listener, SelectRuntimeDialog dialog) {
        this.mData = data;
        this.mSelectedListener = listener;
        this.mDialog = dialog;
    }

    @NonNull
    @Override
    public SelectViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View recyclableView = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_select_multirt_runtime, parent, false);
        return new SelectViewHolder(recyclableView);
    }

    @Override
    public void onBindViewHolder(@NonNull SelectViewHolder holder, int position) {
        holder.bindRuntime(mData.get(position));
    }

    @Override
    public int getItemCount() {
        return mData != null ? mData.size() : 0;
    }

    public class SelectViewHolder extends RecyclerView.ViewHolder {
        final View mainView;
        final Context mContext;
        final TextView mJavaVersionTextView;
        final TextView mFullJavaVersionTextView;
        final TextView mProvidedByLauncherTextView;

        public SelectViewHolder(@NonNull View itemView) {
            super(itemView);
            mainView = itemView;
            mContext = itemView.getContext();
            mJavaVersionTextView = itemView.findViewById(R.id.multirt_view_java_version);
            mFullJavaVersionTextView = itemView.findViewById(R.id.multirt_view_java_version_full);
            mProvidedByLauncherTextView = itemView.findViewById(R.id.multirt_provided_by_launcher);
        }

        public void bindRuntime(Runtime runtime) {
            if (!Objects.equals(runtime.name, "auto")) {
                mProvidedByLauncherTextView.setVisibility(View.GONE);

                if (runtime.versionString != null && Tools.DEVICE_ARCHITECTURE == Architecture.archAsInt(runtime.arch)) {
                    mJavaVersionTextView.setText(runtime.name.replace(".tar.xz", "").replace("-", " "));
                    mFullJavaVersionTextView.setText(runtime.versionString);
                    mFullJavaVersionTextView.setVisibility(View.VISIBLE);

                    mainView.setOnClickListener(v -> selectRuntime(runtime.name));
                    return;
                }

                if (runtime.versionString == null) {
                    mFullJavaVersionTextView.setText(R.string.multirt_runtime_corrupt);
                } else {
                    mFullJavaVersionTextView.setText(mContext.getString(R.string.multirt_runtime_incompatiblearch, runtime.arch));
                }
                mJavaVersionTextView.setText(runtime.name);
                mFullJavaVersionTextView.setTextColor(Color.RED);
            } else {
                mJavaVersionTextView.setText(R.string.install_auto_select);
                mFullJavaVersionTextView.setVisibility(View.GONE);
                mainView.setOnClickListener(v -> selectRuntime(null));
            }
        }

        private void selectRuntime(String jreName) {
            if (mSelectedListener != null) mSelectedListener.onSelected(jreName);
            if (mDialog != null) mDialog.dismiss();
        }
    }
}
