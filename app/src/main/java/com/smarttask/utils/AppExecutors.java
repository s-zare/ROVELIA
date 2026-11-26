package com.smarttask.utils;

import android.os.Handler;
import android.os.Looper;

import androidx.annotation.NonNull;

import java.util.concurrent.Executor;
import java.util.concurrent.Executors;

/**
 * Global executor pools for the whole application.
 * Guarantees that database operations, file I/O, and cryptographic operations
 * never execute on the main UI thread.
 */
public class AppExecutors {

    private static volatile AppExecutors instance;

    private final Executor diskIO;
    private final Executor computation;
    private final Executor mainThread;

    public AppExecutors(Executor diskIO, Executor computation, Executor mainThread) {
        this.diskIO = diskIO;
        this.computation = computation;
        this.mainThread = mainThread;
    }

    public static AppExecutors getInstance() {
        if (instance == null) {
            synchronized (AppExecutors.class) {
                if (instance == null) {
                    instance = new AppExecutors(
                            Executors.newSingleThreadExecutor(),
                            Executors.newFixedThreadPool(Math.max(2, Runtime.getRuntime().availableProcessors() - 1)),
                            new MainThreadExecutor()
                    );
                }
            }
        }
        return instance;
    }

    public Executor diskIO() {
        return diskIO;
    }

    public Executor computation() {
        return computation;
    }

    public Executor mainThread() {
        return mainThread;
    }

    private static class MainThreadExecutor implements Executor {
        private final Handler mainThreadHandler = new Handler(Looper.getMainLooper());

        @Override
        public void execute(@NonNull Runnable command) {
            mainThreadHandler.post(command);
        }
    }
}
