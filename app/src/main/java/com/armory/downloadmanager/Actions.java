package com.armory.downloadmanager;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.Uri;

import com.armory.downloadmanager.core.Names;
import com.armory.downloadmanager.core.Task;

/** Things the user can do with a task, shared by the list and detail screens. */
final class Actions {
    private Actions() {}

    static void open(Activity activity, Task t) {
        if (t.savedUri.isEmpty()) return;
        Uri uri = Uri.parse(t.savedUri);
        String type = Publisher.openType(t.name, t.mime);
        if (type.startsWith("video/") || type.startsWith("audio/")) {
            PlayerActivity.open(activity, t.savedUri, t.name, "", "", "");
            return;
        }
        Intent view = new Intent(Intent.ACTION_VIEW).setDataAndType(uri, type)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        try {
            activity.startActivity(view);
        } catch (ActivityNotFoundException | SecurityException e) {
            Ui.toast(activity, "Open it from your Files app, in Download/Armory");
        }
    }

    static String mainLabel(Task t) {
        switch (t.status) {
            case RUNNING: return t.stream ? "Stop and save" : "Pause";
            case QUEUED: return "Pause";
            case PAUSED: return "Resume";
            case FAILED: return "Retry";
            case DONE: return "Open";
            default: return "Saving";
        }
    }

    static void main(Activity activity, Task t) {
        Engine engine = ArmoryApp.of(activity).engine();
        switch (t.status) {
            case RUNNING:
                if (t.stream) engine.finishRecording(t);
                else engine.pause(t);
                break;
            case QUEUED: engine.pause(t); break;
            case PAUSED:
            case FAILED: engine.resume(t); break;
            case DONE: open(activity, t); break;
            default: break;
        }
    }

    static boolean canSavePartial(Task t) {
        return t.stream && t.streamBytes > 0
                && (t.status == Task.Status.PAUSED || t.status == Task.Status.FAILED);
    }

    static String summary(Task t) {
        StringBuilder s = new StringBuilder();
        long done = t.downloaded();
        if (t.status == Task.Status.DONE) {
            s.append("Saved to Download/Armory, ").append(Names.size(done));
        } else if (t.stream) {
            s.append("Recorded ").append(Names.duration((long) t.recordedSeconds))
                    .append(", ").append(Names.size(done));
        } else if (t.total > 0) {
            s.append(Names.size(done)).append(" of ").append(Names.size(t.total))
                    .append(" (").append(done * 100 / t.total).append("%)");
        } else {
            s.append(Names.size(done));
        }
        if (t.status == Task.Status.RUNNING) {
            s.append("\n").append(Names.size(t.speed)).append("/s");
            if (!t.stream && t.total > 0 && t.speed > 0) {
                s.append(", ").append(Names.duration((t.total - done) / t.speed)).append(" left");
            }
        } else if (t.status != Task.Status.DONE) {
            String state = t.status.name();
            s.append("\n").append(state.charAt(0)).append(state.substring(1).toLowerCase(java.util.Locale.ROOT));
        }
        if (!t.note.isEmpty()) s.append("\n").append(t.note);
        return s.toString();
    }

    static void confirmRemove(Activity activity, Task t, Runnable after) {
        Engine engine = ArmoryApp.of(activity).engine();
        AlertDialog.Builder b = new AlertDialog.Builder(activity)
                .setTitle("Remove download?")
                .setMessage(t.status == Task.Status.DONE
                        ? t.name : "Unfinished data for " + t.name + " will be deleted.")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Remove", (d, w) -> {
                    engine.remove(t, false);
                    after.run();
                });
        if (t.status == Task.Status.DONE) {
            b.setNeutralButton("Delete file too", (d, w) -> {
                engine.remove(t, true);
                after.run();
            });
        }
        b.show();
    }
}
