package com.bayandin.medicamentstateregister;

import android.app.Application;
import android.util.Log;

public class MyApplication extends Application {

    @Override
    public void onCreate() {
        super.onCreate();
        Log.d("MyApplication", "Application started!");
        WorkScheduler.syncUpdateSchedule(this, false);
    }
}
