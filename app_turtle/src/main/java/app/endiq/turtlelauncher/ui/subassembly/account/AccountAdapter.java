package app.endiq.turtlelauncher.ui.subassembly.account;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import app.endiq.turtlelauncher.R;
import app.endiq.turtlelauncher.databinding.ItemAccountManagerBinding;
import app.endiq.turtlelauncher.feature.accounts.AccountUtils;
import app.endiq.turtlelauncher.feature.log.Logging;
import app.endiq.turtlelauncher.feature.rewards.EquippedBadgeStore;
import app.endiq.turtlelauncher.feature.rewards.RedeemApi;
import app.endiq.turtlelauncher.utils.anim.AnimatedIcon;
import app.endiq.turtlelauncher.utils.skin.SkinLoader;

import app.endiq.turtlelauncher.Tools;
import app.endiq.turtlelauncher.value.MinecraftAccount;

import java.util.List;

public class AccountAdapter extends RecyclerView.Adapter<AccountAdapter.Holder> {
    private final List<MinecraftAccount> mData;
    private AccountUpdateListener accountUpdateListener;

    public AccountAdapter(List<MinecraftAccount> mData) {
        this.mData = mData;
    }

    @NonNull
    @Override
    public AccountAdapter.Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new Holder(ItemAccountManagerBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull AccountAdapter.Holder holder, int position) {
        holder.setData(mData.get(position));
    }

    @Override
    public int getItemCount() {
        if (mData != null) {
            return mData.size();
        }
        return 0;
    }

    public void setAccountUpdateListener(AccountUpdateListener accountUpdateListener) {
        this.accountUpdateListener = accountUpdateListener;
    }

    public interface AccountUpdateListener {
        void onViewClick(MinecraftAccount account);
        void onRefresh(MinecraftAccount account);
        void onDelete(MinecraftAccount account);
        /** Opens the Wardrobe (live preview + Change Skin / Change Cape) for account. */
        void onWardrobeOpen(MinecraftAccount account);
    }

    public class Holder extends RecyclerView.ViewHolder {
        private final Context mContext;
        private final ItemAccountManagerBinding binding;

        public Holder(@NonNull ItemAccountManagerBinding binding) {
            super(binding.getRoot());
            this.mContext = binding.getRoot().getContext();
            this.binding = binding;
        }

        public void setData(MinecraftAccount account) {
            if (accountUpdateListener != null) {
                itemView.setOnClickListener(v -> accountUpdateListener.onViewClick(account));
                binding.refresh.setOnClickListener(v -> accountUpdateListener.onRefresh(account));
                binding.delete.setOnClickListener(v -> accountUpdateListener.onDelete(account));
                binding.wardrobeButton.setOnClickListener(v -> accountUpdateListener.onWardrobeOpen(account));
            }

            binding.name.setText(account.username);
            bindEquippedBadge(account);

            String loginType;
            if (AccountUtils.isMicrosoftAccount(account)) {
                setButtonClickable(binding.refresh, true);
                loginType = mContext.getString(R.string.account_microsoft_account);
            } else if (AccountUtils.isOtherLoginAccount(account)) {
                setButtonClickable(binding.refresh, true);
                loginType = account.accountType;
            } else {
                setButtonClickable(binding.refresh, false);
                loginType = mContext.getString(R.string.account_local_account);
            }

            try {
                binding.icon.setImageDrawable(SkinLoader.getAvatarDrawable(mContext, account, mContext.getResources().getDimensionPixelSize(R.dimen._38sdp)));
                // Avatar is set as a Drawable, so the XML AnimatedIconView cannot infer a
                // style: key it by account type so each row still gets its own motion.
                AnimatedIcon.bindNamed(binding.icon, "account_" + account.username);
            } catch (Exception e) {
                Logging.e("AccountAdapter", "Failed to load avatar.", e);
            }

            binding.loginType.setText(loginType);
        }

        private void bindEquippedBadge(MinecraftAccount account) {
            binding.equippedBadge.setVisibility(View.GONE);
            binding.equippedBadge.setImageDrawable(null);
            try {
                RedeemApi.Reward reward = EquippedBadgeStore.equippedReward(mContext, account);
                if (reward == null) return;

                String path = "badges/" + reward.getArtId() + ".png";
                try (java.io.InputStream input = app.endiq.turtlelauncher.feature.unpack.BundledCosmeticAssets.open(mContext, path)) {
                    Bitmap bitmap = BitmapFactory.decodeStream(input);
                    if (bitmap != null) {
                        binding.equippedBadge.setImageBitmap(bitmap);
                        binding.equippedBadge.setContentDescription(reward.getName());
                        binding.equippedBadge.setVisibility(View.VISIBLE);
                    }
                }
            } catch (Exception e) {
                Logging.e("AccountAdapter", "Failed to load equipped reward badge.", e);
            }
        }

        private void setButtonClickable(View button, boolean clickable) {
            button.setAlpha(clickable ? 1.0f : 0.5f);
            button.setEnabled(clickable);
        }
    }
}
