package com.liskovsoft.smartyoutubetv2.tv.ui.playback.chatreplay;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Holds VOD chat replay messages and releases them in sync
 * with the current playback position.
 */
public class LiveChatReplayBuffer {

    public static class Message {
        public final long offsetMs;
        public final String author;
        public final String text;

        public Message(long offsetMs, String author, String text) {
            this.offsetMs = offsetMs;
            this.author = author;
            this.text = text;
        }
    }

    private final TreeMap<Long, List<Message>> pending = new TreeMap<>();
    private long lastPositionMs = -1;

    public void add(Message message) {
        List<Message> list = pending.get(message.offsetMs);
        if (list == null) {
            list = new ArrayList<>();
            pending.put(message.offsetMs, list);
        }
        list.add(message);
    }

    public void addAll(List<Message> messages) {
        for (Message message : messages) {
            add(message);
        }
    }

    /**
     * Call on every player tick.
     * Returns messages whose time has come, in order.
     * Returns null when the user seeked and the chat view
     * must be cleared and refetched from the new position.
     */
    public List<Message> poll(long positionMs) {
        if (lastPositionMs >= 0 && Math.abs(positionMs - lastPositionMs) > 5000) {
            pending.clear();
            lastPositionMs = positionMs;
            return null;
        }
        lastPositionMs = positionMs;

        List<Message> ready = new ArrayList<>();
        while (!pending.isEmpty() && pending.firstKey() <= positionMs) {
            Map.Entry<Long, List<Message>> entry = pending.pollFirstEntry();
            ready.addAll(entry.getValue());
        }
        return ready;
    }

    public boolean needsFetch() {
        return pending.size() < 3;
    }

    public void clear() {
        pending.clear();
        lastPositionMs = -1;
    }
}
