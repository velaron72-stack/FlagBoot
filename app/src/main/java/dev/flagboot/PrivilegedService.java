package dev.flagboot;

import android.content.Context;
import android.os.ParcelFileDescriptor;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.TimeUnit;

public class PrivilegedService extends IPrivileged.Stub {
    private static final int OUTPUT_LIMIT = 65536;
    private static final long TIMEOUT_SECONDS = 90;

    public PrivilegedService() {
    }

    public PrivilegedService(Context context) {
    }

    @Override
    public void destroy() {
        System.exit(0);
    }

    @Override
    public int uid() {
        return android.os.Process.myUid();
    }

    @Override
    public String exec(String command) {
        Process process = null;
        try {
            process = new ProcessBuilder("sh", "-c", command).redirectErrorStream(true).start();
            process.getOutputStream().close();
            String output = drain(process.getInputStream());
            if (!process.waitFor(TIMEOUT_SECONDS, TimeUnit.SECONDS)) {
                return "-2\ntimeout";
            }
            return process.exitValue() + "\n" + output;
        } catch (Exception e) {
            return "-1\n" + e;
        } finally {
            if (process != null) {
                process.destroy();
            }
        }
    }

    @Override
    public String writeFile(String path, String content) {
        try {
            File file = new File(path);
            File parent = file.getParentFile();
            if (parent != null && !parent.exists() && !parent.mkdirs()) {
                return "mkdir failed: " + parent;
            }
            try (FileOutputStream out = new FileOutputStream(file, false)) {
                out.write(content.getBytes(StandardCharsets.UTF_8));
                out.getFD().sync();
            }
            file.setReadable(true, false);
            return "";
        } catch (Exception e) {
            return e.toString();
        }
    }

    @Override
    public String readFile(String path) {
        File file = new File(path);
        if (!file.isFile()) {
            return null;
        }
        try (FileInputStream in = new FileInputStream(file)) {
            return drain(in);
        } catch (IOException e) {
            return null;
        }
    }

    @Override
    public String installApk(ParcelFileDescriptor apk, long size) {
        Process process = null;
        try {
            process = new ProcessBuilder("pm", "install", "-r", "-S", String.valueOf(size))
                    .redirectErrorStream(true)
                    .start();
            try (InputStream in = new ParcelFileDescriptor.AutoCloseInputStream(apk);
                 OutputStream out = process.getOutputStream()) {
                byte[] buffer = new byte[65536];
                int read;
                while ((read = in.read(buffer)) > 0) {
                    out.write(buffer, 0, read);
                }
                out.flush();
            }
            String output = drain(process.getInputStream());
            if (!process.waitFor(TIMEOUT_SECONDS, TimeUnit.SECONDS)) {
                return "-2\ntimeout";
            }
            return process.exitValue() + "\n" + output;
        } catch (Exception e) {
            return "-1\n" + e;
        } finally {
            if (process != null) {
                process.destroy();
            }
        }
    }

    private static String drain(InputStream in) throws IOException {
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        byte[] chunk = new byte[4096];
        int read;
        while ((read = in.read(chunk)) > 0) {
            if (buffer.size() < OUTPUT_LIMIT) {
                buffer.write(chunk, 0, read);
            }
        }
        return new String(buffer.toByteArray(), StandardCharsets.UTF_8);
    }
}
