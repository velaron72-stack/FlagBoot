package dev.flagboot;

import android.os.ParcelFileDescriptor;

interface IPrivileged {
    void destroy() = 16777114;
    int uid() = 1;
    String exec(String command) = 2;
    String writeFile(String path, String content) = 3;
    String readFile(String path) = 4;
    String installApk(in ParcelFileDescriptor apk, long size) = 5;
}
