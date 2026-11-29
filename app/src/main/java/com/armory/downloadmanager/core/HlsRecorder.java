package com.armory.downloadmanager.core;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.RandomAccessFile;
import java.net.HttpURLConnection;
import java.nio.charset.StandardCharsets;

/** Records a live HLS stream, or downloads a finished one, into a single file. */
public final class HlsRecorder {
    private static final int MAX_PART = 96 * 1024 * 1024;

    private static final class Body {
        byte[] data;
        String finalUrl;
    }

    /** Returns when the stream ends or the control is stopped or finished. */
    public void record(Task task, File file, RunControl control, SpeedLimiter limiter) throws IOException {
        HlsPlaylist playlist = load(task, task.url, control, limiter);
        if (playlist == null) return;
        String mediaUrl = task.url;
        if (!playlist.variants.isEmpty()) {
            if (playlist.encrypted) throw protectedStream();
            HlsPlaylist.Variant v = playlist.choose(task.maxHeight);
            if (v == null) throw new FatalException("No playable quality found");
            if (playlist.separateAudio.contains(v.audioGroup)) {
                throw new FatalException("This stream keeps audio separate, which recording does not support");
            }
            mediaUrl = v.url;
            playlist = load(task, mediaUrl, control, limiter);
            if (playlist == null) return;
        }

        try (RandomAccessFile out = new RandomAccessFile(file, "rw")) {
            if (out.length() < task.streamBytes) {
                task.streamBytes = 0;
                task.lastSequence = -1;
                task.recordedSeconds = 0;
            }
            out.setLength(task.streamBytes);      // drop any half written part
            out.seek(task.streamBytes);
            long lastNew = System.currentTimeMillis();
            int playlistErrors = 0;

            while (!control.halted()) {
                check(playlist);
                if (task.streamBytes == 0) setExtension(task, playlist);
                // A live server that restarted numbers its parts from the beginning again.
                if (!playlist.ended && !playlist.parts.isEmpty()) {
                    long newest = playlist.parts.get(playlist.parts.size() - 1).sequence;
                    if (newest + playlist.parts.size() < task.lastSequence) task.lastSequence = -1;
                }
                for (HlsPlaylist.Part part : playlist.parts) {
                    if (control.halted()) break;
                    if (part.sequence <= task.lastSequence) continue;
                    if (task.streamBytes == 0 && !playlist.initUrl.isEmpty()) {
                        Body init = fetchWithRetry(task, playlist.initUrl, control, limiter);
                        if (init == null) break;
                        append(task, out, init.data);
                    }
                    Body body;
                    try {
                        body = fetchWithRetry(task, part.url, control, limiter);
                    } catch (FatalException e) {
                        throw e;
                    } catch (IOException e) {
                        if (playlist.ended) throw e;     // a finished video must be complete
                        task.lastSequence = part.sequence;
                        task.note = "Skipped a missing part";
                        continue;
                    }
                    if (body == null) break;
                    append(task, out, body.data);
                    task.lastSequence = part.sequence;
                    task.recordedSeconds += part.seconds;
                    lastNew = System.currentTimeMillis();
                }
                if (control.halted() || playlist.ended) break;

                long idleLimit = Math.max(60000L, playlist.targetSeconds * 6000L);
                if (System.currentTimeMillis() - lastNew > idleLimit) break;   // broadcast over
                control.sleep(Math.max(1000L, playlist.targetSeconds * 500L));
                if (control.halted()) break;
                try {
                    HlsPlaylist next = load(task, mediaUrl, control, limiter);
                    if (next != null) playlist = next;
                    playlistErrors = 0;
                } catch (FatalException e) {
                    throw e;
                } catch (IOException e) {
                    if (++playlistErrors >= 5) throw e;
                }
            }
        }
        if (!control.halted() && task.streamBytes == 0) throw new IOException("The stream sent no data");
    }

    private static FatalException protectedStream() {
        return new FatalException("This stream is encrypted or protected and cannot be recorded");
    }

    private static void check(HlsPlaylist p) throws FatalException {
        if (p.encrypted) throw protectedStream();
        if (p.byteRanges) throw new FatalException("This stream format (byte ranges) is not supported");
    }

    private static void setExtension(Task task, HlsPlaylist p) {
        String ext = ".ts";
        if (!p.initUrl.isEmpty()) {
            ext = ".mp4";
        } else if (!p.parts.isEmpty() && p.parts.get(0).url.split("\\?")[0].endsWith(".aac")) {
            ext = ".aac";
        }
        String base = task.name.isEmpty() ? "stream" : task.name;
        base = base.replaceAll("(?i)\\.(m3u8|ts|mp4|aac)$", "");
        task.name = Names.clean(base + ext);
        task.mime = ext.equals(".ts") ? "video/mp2t" : ext.equals(".mp4") ? "video/mp4" : "audio/aac";
    }

    private static void append(Task task, RandomAccessFile out, byte[] data) throws FatalException {
        try {
            out.write(data);
        } catch (IOException e) {
            throw new FatalException("Cannot write to storage: " + e.getMessage());
        }
        task.streamBytes += data.length;
    }

    private HlsPlaylist load(Task task, String url, RunControl control, SpeedLimiter limiter) throws IOException {
        Body body = fetch(task, url, control, limiter, 4 * 1024 * 1024);
        if (body == null) return null;
        return HlsPlaylist.parse(new String(body.data, StandardCharsets.UTF_8), body.finalUrl);
    }

    private Body fetchWithRetry(Task task, String url, RunControl control, SpeedLimiter limiter) throws IOException {
        IOException last = null;
        for (int attempt = 0; attempt < 3 && !control.halted(); attempt++) {
            try {
                return fetch(task, url, control, limiter, MAX_PART);
            } catch (FatalException e) {
                throw e;
            } catch (IOException e) {
                last = e;
                control.sleep(1000L * (attempt + 1));
            }
        }
        if (control.halted() || last == null) return null;
        throw last;
    }

    /** Returns null if stopped before the whole body arrived. */
    private Body fetch(Task task, String url, RunControl control, SpeedLimiter limiter, int max) throws IOException {
        HttpURLConnection c = Http.open(task, url, null);
        try (InputStream in = c.getInputStream()) {
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            byte[] buffer = new byte[64 * 1024];
            int n;
            while ((n = in.read(buffer)) >= 0) {
                if (control.halted()) return null;
                limiter.acquire(n, control);
                bytes.write(buffer, 0, n);
                if (bytes.size() > max) {
                    throw new FatalException("This link is a continuous file, not an HLS stream");
                }
            }
            long expected = c.getContentLengthLong();
            if (expected >= 0 && bytes.size() < expected) throw new IOException("Connection closed early");
            Body body = new Body();
            body.data = bytes.toByteArray();
            body.finalUrl = c.getURL().toString();
            return body;
        } finally {
            c.disconnect();
        }
    }
}
