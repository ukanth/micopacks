package dev.ukanth.iconmgr.backup;

import android.content.ContentResolver;
import android.net.Uri;

import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.Set;

import dev.ukanth.iconmgr.App;
import dev.ukanth.iconmgr.R;

public class BackupModel extends ViewModel {
    final MutableLiveData<Integer> status = new MutableLiveData<>();
    private final BackupStore store = new BackupStore();
    private final ContentResolver resolver = App.getContext().getContentResolver();
    static final int BUSY = -1;
    Backup review;
    Backup references;
    Set<String> installed = new HashSet<>();

    public BackupModel() {
        reset();
    }

    void reset() {
        review = null;
        run(0, R.string.backup_invalid, () -> {});
    }

    void export(Uri uri, boolean includeHistory) {
        run(R.string.backup_exported, R.string.backup_failed, () -> {
            String json = Backup.JSON.toJson(store.export(includeHistory));
            byte[] data = json.getBytes(StandardCharsets.UTF_8);
            if (data.length > Backup.MAX_BYTES) throw new IOException();
            Backup.parse(json);
            try (OutputStream stream = resolver.openOutputStream(uri, "wt")) {
                if (stream == null) throw new IOException();
                stream.write(data);
            }
        });
    }

    void inspect(Uri uri) {
        run(R.string.backup_review, R.string.backup_invalid, () -> {
            try (InputStream stream = resolver.openInputStream(uri)) {
                if (stream == null) throw new IOException();
                ByteArrayOutputStream bytes = new ByteArrayOutputStream();
                byte[] buffer = new byte[8192];
                int n;
                while ((n = stream.read(buffer)) != -1) {
                    if (bytes.size() + n > Backup.MAX_BYTES) throw new IOException();
                    bytes.write(buffer, 0, n);
                }
                review = Backup.parse(new String(bytes.toByteArray(), StandardCharsets.UTF_8));
            }
        });
    }

    void restore(boolean replace) {
        if (review == null || status.getValue() != R.string.backup_review) return;
        run(R.string.backup_restored, R.string.backup_restore_failed, () -> {
            store.restore(review, replace);
            review = null;
        });
    }

    private interface Task {
        void execute() throws IOException;
    }

    private void run(int success, int failure, Task task) {
        status.setValue(BUSY);
        App.getInstance().getDbExecutor().execute(() -> {
            try {
                task.execute();
                references = review != null ? review : store.pending();
                installed = new HashSet<>(store.installed().keySet());
                status.postValue(success);
            } catch (IOException | RuntimeException e) {
                review = null;
                references = null;
                status.postValue(failure);
            }
        });
    }
}
