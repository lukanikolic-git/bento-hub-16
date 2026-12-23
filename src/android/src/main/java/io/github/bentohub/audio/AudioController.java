package io.github.bentohub.audio;

import io.github.bentohub.R;
import io.github.bentohub.sync.PcBridge;
import io.github.bentohub.util.Lang;

/** Tablet nema Bluetooth: zvuk ide sa PC-a, tablet je daljinski (Spotify, YouTube, lokalna muzika). */
public final class AudioController {
    private AudioController() { }

    public static String title(PcBridge.Status s) {
        if (!s.online()) return Lang.s(R.string.pc_not_connected);
        if (!s.hasMedia || s.title == null || s.title.length() == 0) return Lang.s(R.string.nothing_playing);
        return s.title;
    }

    public static String subtitle(PcBridge.Status s) {
        if (s.state == PcBridge.SEARCHING) return Lang.s(R.string.bridge_searching);
        if (!s.online()) return Lang.s(R.string.bridge_start_on_pc);
        StringBuilder b = new StringBuilder();
        if (s.hasMedia && s.artist != null && s.artist.length() > 0) b.append(s.artist).append(" · ");
        if (s.hasMedia && s.source != null && s.source.length() > 0) b.append(s.source).append(" · ");
        b.append(s.pcName != null ? s.pcName : "PC");
        return b.toString();
    }
}
