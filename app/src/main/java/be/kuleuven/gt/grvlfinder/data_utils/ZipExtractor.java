package be.kuleuven.gt.grvlfinder.data_utils;

import android.util.Log;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * Extracts HGT files from ZIP archives
 * Single Responsibility: ZIP extraction and validation
 */
public class ZipExtractor implements IZipExtractor {
    private static final String TAG = "ZipExtractor";
    private static final int BUFFER_SIZE = 8192;
    private static final long SRTM3_SIZE = 1201 * 1201 * 2;
    private static final long SRTM1_SIZE = 3601 * 3601 * 2;
    private static final long MIN_VALID_SIZE = 1000000;

    private final File outputDir;

    public ZipExtractor(File outputDir) {
        this.outputDir = outputDir;
    }

    /**
     * Extract all .hgt files from a ZIP archive
     * @return Number of successfully extracted tiles
     */
    @Override
    public int extractAllHgtFromZip(File zipFile) {
        ZipInputStream zis = null;
        int count = 0;

        try {
            zis = new ZipInputStream(new FileInputStream(zipFile));
            ZipEntry entry;

            while ((entry = zis.getNextEntry()) != null) {
                if (isHgtFile(entry)) {
                    if (extractEntry(zis, entry)) {
                        count++;
                    }
                }
                zis.closeEntry();
            }

        } catch (Exception e) {
            Log.e(TAG, "Error extracting zip", e);
        } finally {
            closeQuietly(zis);
        }

        return count;
    }

    private boolean isHgtFile(ZipEntry entry) {
        String fileName = new File(entry.getName()).getName();
        return fileName.toLowerCase().endsWith(".hgt");
    }

    private boolean extractEntry(ZipInputStream zis, ZipEntry entry) {
        String fileName = new File(entry.getName()).getName();
        File outputFile = new File(outputDir, fileName);
        FileOutputStream fos = null;

        try {
            fos = new FileOutputStream(outputFile);
            long totalBytes = copyStream(zis, fos);
            fos.close();

            if (isValidHgtSize(totalBytes)) {
                Log.d(TAG, "  Extracted: " + fileName + " (" + totalBytes + " bytes)");
                return true;
            } else {
                Log.w(TAG, "  Invalid size for " + fileName + ": " + totalBytes + " bytes");
                outputFile.delete();
                return false;
            }

        } catch (Exception e) {
            Log.e(TAG, "Error extracting entry: " + fileName, e);
            if (outputFile.exists()) {
                outputFile.delete();
            }
            return false;
        } finally {
            closeQuietly(fos);
        }
    }

    private long copyStream(ZipInputStream in, FileOutputStream out) throws Exception {
        byte[] buffer = new byte[BUFFER_SIZE];
        int len;
        long totalBytes = 0;

        while ((len = in.read(buffer)) > 0) {
            out.write(buffer, 0, len);
            totalBytes += len;
        }

        return totalBytes;
    }

    private boolean isValidHgtSize(long size) {
        return size == SRTM3_SIZE || size == SRTM1_SIZE || size > MIN_VALID_SIZE;
    }

    private void closeQuietly(AutoCloseable closeable) {
        try {
            if (closeable != null) {
                closeable.close();
            }
        } catch (Exception e) {
            // Ignore
        }
    }
}