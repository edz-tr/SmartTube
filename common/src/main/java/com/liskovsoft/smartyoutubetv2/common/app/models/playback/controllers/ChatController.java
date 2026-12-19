package com.liskovsoft.smartyoutubetv2.common.app.models.playback.controllers;

import android.os.SystemClock;

import com.liskovsoft.mediaserviceinterfaces.LiveChatService;
import com.liskovsoft.mediaserviceinterfaces.data.ChatItem;
import com.liskovsoft.mediaserviceinterfaces.data.MediaItemMetadata;
import com.liskovsoft.sharedutils.mylogger.Log;
import com.liskovsoft.sharedutils.rx.RxHelper;
import com.liskovsoft.smartyoutubetv2.common.R;
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.BasePlayerController;
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.manager.PlayerUI;
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.ui.ChatReceiver;
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.ui.ChatReceiverImpl;
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.ui.OptionItem;
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.ui.UiOptionItem;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.AppDialogPresenter;
import com.liskovsoft.youtubeapi.service.YouTubeServiceManager;
import io.reactivex.Observable;
import io.reactivex.disposables.Disposable;

import java.util.ArrayList;
import java.util.List;

public class ChatController extends BasePlayerController {
    private static final String TAG = ChatController.class.getSimpleName();
    /**
     * NOTE: Don't remove duplicates! They contain different chars.
     */
    private static final String[] BLACK_LIST = {". XYZ", ". ХYZ", "⠄XYZ", "⠄ХYZ", "Ricardo Merlino", "⠄СОM", ".COM", ".СОM", ". COM"};
    private LiveChatService mChatService;
    private Disposable mChatAction;
    private String mLiveChatKey;
    private boolean mIsChatReplay;

    // Player konumu takibi (chat replay senkronu için)
    private volatile long mPositionMs;
    private volatile long mPositionUpdatedAt;
    private volatile boolean mPlaying;
    private volatile float mSpeed = 1f;

    @Override
    public void onInit() {
        mChatService = YouTubeServiceManager.instance().getLiveChatService();
    }

    @Override
    public void onMetadata(MediaItemMetadata metadata) {
        if (getPlayer() == null) {
            return;
        }

        mLiveChatKey = metadata != null ? metadata.getLiveChatKey() : null;
        mIsChatReplay = metadata != null && metadata.isLiveChatReplay();
        updatePosition(getVideo() != null ? getVideo().getPositionMs() : 0);

        if (mLiveChatKey != null) {
            getPlayer().setButtonState(R.id.action_chat, getPlayerData().isLiveChatEnabled() ? PlayerUI.BUTTON_ON : PlayerUI.BUTTON_OFF);
        }

        if (getPlayerData().isLiveChatEnabled()) {
            openLiveChat();
        }
    }

    @Override
    public void onSeekPositionChanged(long positionMs) {
        updatePosition(positionMs);
    }

    @Override
    public void onPlay() {
        updatePosition(getCurrentPositionMs());
        mPlaying = true;
    }

    @Override
    public void onPause() {
        updatePosition(getCurrentPositionMs());
        mPlaying = false;
    }

    @Override
    public void onSpeedChanged(float speed) {
        updatePosition(getCurrentPositionMs());
        mSpeed = speed > 0 ? speed : 1f;
    }

    private void updatePosition(long positionMs) {
        mPositionMs = Math.max(0, positionMs);
        mPositionUpdatedAt = SystemClock.elapsedRealtime();
    }

    private long getCurrentPositionMs() {
        if (!mPlaying) {
            return mPositionMs;
        }
        long elapsed = SystemClock.elapsedRealtime() - mPositionUpdatedAt;
        return mPositionMs + (long) (elapsed * mSpeed);
    }

    private void openLiveChat() {
        disposeActions();

        if (mLiveChatKey == null || getPlayer() == null) {
            return;
        }

        ChatReceiver chatReceiver = new ChatReceiverImpl();
        getPlayer().setChatReceiver(chatReceiver);

        Observable<ChatItem> chatObservable = mIsChatReplay
                ? mChatService.openLiveChatReplayObserve(mLiveChatKey, this::getCurrentPositionMs)
                : mChatService.openLiveChatObserve(mLiveChatKey);

        mChatAction = chatObservable
                .subscribe(
                        chatItem -> {
                            Log.d(TAG, chatItem.getMessage());
                            if (checkItem(chatItem)) {
                                chatReceiver.addChatItem(chatItem);
                            }
                        },
                        error -> {
                            Log.e(TAG, error.getMessage());
                            error.printStackTrace();
                        },
                        () -> Log.e(TAG, "Live chat session has been closed")
                );
    }

    @Override
    public void onButtonClicked(int buttonId, int buttonState) {
        if (buttonId == R.id.action_chat) {
            if (mLiveChatKey != null) {
                enableLiveChat(buttonState != PlayerUI.BUTTON_ON);
            }
        }
    }

    @Override
    public void onButtonLongClicked
