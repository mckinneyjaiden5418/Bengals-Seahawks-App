package com.mckinneyjaiden.bengalsseahawksapp.updates;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.MutableLiveData;

import com.mckinneyjaiden.bengalsseahawksapp.R;

import java.io.File;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class UpdateModel extends AndroidViewModel {
    final MutableLiveData<Integer> status = new MutableLiveData<>(R.string.update_checking);
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    Release release;
    File apk;

    public UpdateModel(@NonNull Application app) {
        super(app);
        executor.execute(() -> {
            try {
                release = UpdateClient.latest();
                status.postValue(release == null ? R.string.update_current : R.string.update_found);
            } catch (Exception unavailable) {
                status.postValue(R.string.update_check_failed);
            }
        });
    }

    void download() {
        status.setValue(R.string.update_downloading);
        executor.execute(() -> {
            try {
                apk = UpdateClient.download(getApplication(), release);
                status.postValue(R.string.update_ready);
            } catch (Exception failed) {
                status.postValue(R.string.update_failed);
            }
        });
    }

    @Override protected void onCleared() {
        executor.shutdownNow();
    }
}
