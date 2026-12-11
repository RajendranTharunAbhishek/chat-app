package uk.ac.wlv.simplechatapplication.utils;

import android.content.ContentResolver;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Matrix;
import android.media.ExifInterface;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.util.LruCache;
import android.widget.ImageView;

import androidx.core.content.FileProvider;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import uk.ac.wlv.simplechatapplication.R;

public class ImageUtils {

    private static final String TAG = "ImageUtils";
    private static final String IMAGES_DIR = "chat_images";

    private static final Handler MAIN_HANDLER = new Handler(Looper.getMainLooper());
    private static final ExecutorService EXECUTOR = Executors.newFixedThreadPool(4);

    // In-memory bitmap cache to make scrolling smooth and prevent OOM
    private static final int MAX_CACHE_SIZE_KB = (int) (Runtime.getRuntime().maxMemory() / 1024 / 8);
    private static final LruCache<String, Bitmap> MEMORY_CACHE = new LruCache<String, Bitmap>(Math.max(1024, MAX_CACHE_SIZE_KB)) {
        @Override
        protected int sizeOf(String key, Bitmap bitmap) {
            return bitmap != null ? bitmap.getByteCount() / 1024 : 0;
        }
    };

    /**
     * Saves an attached image (from gallery content:// URI or camera file:// URI)
     * permanently into the application's private internal storage on the device.
     *
     * @param context Application or Activity context
     * @param sourceUri The temporary Uri returned by gallery or camera
     * @param messageId Unique identifier for this message
     * @return Permanent file URI string (file:///data/...) to store in SQLite database
     */
    public static String saveImageLocally(Context context, Uri sourceUri, String messageId) {
        if (context == null || sourceUri == null) {
            return null;
        }

        try {
            File imagesFolder = new File(context.getFilesDir(), IMAGES_DIR);
            if (!imagesFolder.exists()) {
                imagesFolder.mkdirs();
            }

            String safeId = messageId != null ? messageId.replaceAll("[^a-zA-Z0-9_-]", "") : String.valueOf(System.currentTimeMillis());
            File destinationFile = new File(imagesFolder, "img_" + safeId + ".jpg");

            // Open stream from ContentResolver or directly from file
            try (InputStream in = openInputStream(context, sourceUri);
                 OutputStream out = new FileOutputStream(destinationFile)) {
                if (in == null) {
                    Log.e(TAG, "Cannot open input stream for source URI: " + sourceUri);
                    return null;
                }

                byte[] buffer = new byte[16384];
                int bytesRead;
                while ((bytesRead = in.read(buffer)) != -1) {
                    out.write(buffer, 0, bytesRead);
                }
                out.flush();
            }

            if (destinationFile.exists() && destinationFile.length() > 0) {
                // If the source was a temporary camera file, clean it up
                cleanupTempCameraFile(sourceUri);
                return Uri.fromFile(destinationFile).toString();
            } else {
                Log.e(TAG, "Saved destination file is missing or empty: " + destinationFile);
            }
        } catch (Exception e) {
            Log.e(TAG, "Failed to save image locally", e);
        }

        return sourceUri.toString();
    }

    /**
     * Opens an InputStream for a given Uri, supporting content://, file://, and absolute paths.
     */
    public static InputStream openInputStream(Context context, Uri uri) {
        if (context == null || uri == null) return null;

        try {
            String scheme = uri.getScheme();
            if (ContentResolver.SCHEME_CONTENT.equals(scheme) || ContentResolver.SCHEME_ANDROID_RESOURCE.equals(scheme)) {
                return context.getContentResolver().openInputStream(uri);
            } else if (ContentResolver.SCHEME_FILE.equals(scheme) && uri.getPath() != null) {
                File file = new File(uri.getPath());
                if (file.exists()) {
                    return new FileInputStream(file);
                }
            } else if (uri.getPath() != null) {
                File file = new File(uri.getPath());
                if (file.exists()) {
                    return new FileInputStream(file);
                }
            }
            return context.getContentResolver().openInputStream(uri);
        } catch (Exception e) {
            Log.w(TAG, "Could not open stream for URI: " + uri, e);
            // Fallback: try raw path as file
            if (uri.getPath() != null) {
                try {
                    File file = new File(uri.getPath());
                    if (file.exists()) {
                        return new FileInputStream(file);
                    }
                } catch (Exception ignored) {
                }
            }
            return null;
        }
    }

    private static void cleanupTempCameraFile(Uri sourceUri) {
        try {
            if ("file".equalsIgnoreCase(sourceUri.getScheme()) && sourceUri.getPath() != null) {
                File file = new File(sourceUri.getPath());
                if (file.exists() && file.getName().startsWith("JPEG_")) {
                    file.delete();
                }
            }
        } catch (Exception ignored) {
        }
    }

    /**
     * Loads a downsampled, orientation-corrected bitmap from the given URI or path string,
     * using the in-memory cache when available to prevent jank.
     */
    public static Bitmap loadBitmapSampled(Context context, String uriString, int reqWidth, int reqHeight) {
        if (context == null || uriString == null || uriString.trim().isEmpty()) {
            return null;
        }

        String cacheKey = uriString + "_" + reqWidth + "x" + reqHeight;
        Bitmap cached = MEMORY_CACHE.get(cacheKey);
        if (cached != null && !cached.isRecycled()) {
            return cached;
        }

        Uri uri = Uri.parse(uriString);
        File localFile = resolveLocalFile(uriString);

        try {
            // Step 1: Decode image dimensions only
            BitmapFactory.Options options = new BitmapFactory.Options();
            options.inJustDecodeBounds = true;

            if (localFile != null && localFile.exists()) {
                BitmapFactory.decodeFile(localFile.getAbsolutePath(), options);
            } else {
                try (InputStream in = openInputStream(context, uri)) {
                    if (in == null) return null;
                    BitmapFactory.decodeStream(in, null, options);
                }
            }

            if (options.outWidth <= 0 || options.outHeight <= 0) {
                return null;
            }

            // Step 2: Calculate inSampleSize to downsample image memory footprint
            options.inSampleSize = calculateInSampleSize(options, reqWidth, reqHeight);
            options.inJustDecodeBounds = false;
            options.inPreferredConfig = Bitmap.Config.RGB_565;

            // Step 3: Decode bitmap
            Bitmap decodedBitmap;
            if (localFile != null && localFile.exists()) {
                decodedBitmap = BitmapFactory.decodeFile(localFile.getAbsolutePath(), options);
            } else {
                try (InputStream in = openInputStream(context, uri)) {
                    if (in == null) return null;
                    decodedBitmap = BitmapFactory.decodeStream(in, null, options);
                }
            }

            if (decodedBitmap == null) {
                return null;
            }

            // Step 4: Handle EXIF orientation rotation
            int rotation = getExifRotation(context, uri, localFile);
            Bitmap finalBitmap = decodedBitmap;
            if (rotation != 0) {
                Matrix matrix = new Matrix();
                matrix.postRotate(rotation);
                try {
                    Bitmap rotated = Bitmap.createBitmap(decodedBitmap, 0, 0,
                            decodedBitmap.getWidth(), decodedBitmap.getHeight(), matrix, true);
                    if (rotated != decodedBitmap) {
                        decodedBitmap.recycle();
                        finalBitmap = rotated;
                    }
                } catch (Throwable t) {
                    Log.w(TAG, "Failed to rotate bitmap", t);
                }
            }

            MEMORY_CACHE.put(cacheKey, finalBitmap);
            return finalBitmap;
        } catch (Throwable t) {
            Log.e(TAG, "Error decoding bitmap from " + uriString, t);
            return null;
        }
    }

    private static int calculateInSampleSize(BitmapFactory.Options options, int reqWidth, int reqHeight) {
        final int height = options.outHeight;
        final int width = options.outWidth;
        int inSampleSize = 1;

        if (height > reqHeight || width > reqWidth) {
            final int halfHeight = height / 2;
            final int halfWidth = width / 2;

            while ((halfHeight / inSampleSize) >= reqHeight && (halfWidth / inSampleSize) >= reqWidth) {
                inSampleSize *= 2;
            }
        }
        return Math.max(1, inSampleSize);
    }

    private static int getExifRotation(Context context, Uri uri, File localFile) {
        try {
            ExifInterface exif = null;
            if (localFile != null && localFile.exists()) {
                exif = new ExifInterface(localFile.getAbsolutePath());
            } else if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.N) {
                try (InputStream in = openInputStream(context, uri)) {
                    if (in != null) {
                        exif = new ExifInterface(in);
                    }
                }
            }

            if (exif != null) {
                int orientation = exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL);
                switch (orientation) {
                    case ExifInterface.ORIENTATION_ROTATE_90:
                        return 90;
                    case ExifInterface.ORIENTATION_ROTATE_180:
                        return 180;
                    case ExifInterface.ORIENTATION_ROTATE_270:
                        return 270;
                    default:
                        return 0;
                }
            }
        } catch (Exception ignored) {
        }
        return 0;
    }

    /**
     * Resolves a URI string to a File on the local filesystem if applicable.
     */
    public static File resolveLocalFile(String uriString) {
        if (uriString == null) return null;
        try {
            if (uriString.startsWith("file://")) {
                Uri uri = Uri.parse(uriString);
                if (uri.getPath() != null) {
                    return new File(uri.getPath());
                }
            } else if (uriString.startsWith("/")) {
                return new File(uriString);
            }
        } catch (Exception ignored) {
        }
        return null;
    }

    /**
     * Asynchronously loads a sampled bitmap into an ImageView, verifying tags to avoid
     * RecyclerView recycling glitches.
     */
    public static void loadImageIntoView(ImageView imageView, String uriString, int reqWidth, int reqHeight) {
        if (imageView == null) return;

        if (uriString == null || uriString.trim().isEmpty()) {
            imageView.setImageResource(R.drawable.ic_gallery);
            return;
        }

        imageView.setTag(uriString);

        // Check memory cache first
        String cacheKey = uriString + "_" + reqWidth + "x" + reqHeight;
        Bitmap cached = MEMORY_CACHE.get(cacheKey);
        if (cached != null && !cached.isRecycled()) {
            imageView.setImageBitmap(cached);
            return;
        }

        // Show placeholder or clear while loading
        imageView.setImageResource(R.drawable.ic_gallery);

        final Context appContext = imageView.getContext().getApplicationContext();
        EXECUTOR.execute(() -> {
            Bitmap bitmap = loadBitmapSampled(appContext, uriString, reqWidth, reqHeight);
            MAIN_HANDLER.post(() -> {
                Object currentTag = imageView.getTag();
                if (uriString.equals(currentTag)) {
                    if (bitmap != null && !bitmap.isRecycled()) {
                        imageView.setImageBitmap(bitmap);
                    } else {
                        imageView.setImageResource(R.drawable.ic_gallery);
                    }
                }
            });
        });
    }

    /**
     * Deletes the persistent image file from internal storage if it belongs to this app.
     */
    public static void deleteImageFile(String uriString) {
        if (uriString == null || uriString.trim().isEmpty()) return;
        try {
            File file = resolveLocalFile(uriString);
            if (file != null && file.exists() && file.getAbsolutePath().contains(IMAGES_DIR)) {
                file.delete();
            }
        } catch (Exception e) {
            Log.w(TAG, "Failed to delete image file: " + uriString, e);
        }
    }

    /**
     * Returns a sharable FileProvider content:// Uri for a stored image.
     */
    public static Uri getSharableFileProviderUri(Context context, String uriString) {
        if (context == null || uriString == null || uriString.trim().isEmpty()) {
            return null;
        }

        try {
            File file = resolveLocalFile(uriString);
            if (file != null && file.exists()) {
                return FileProvider.getUriForFile(context,
                        context.getApplicationContext().getPackageName() + ".fileprovider",
                        file);
            }
        } catch (Exception e) {
            Log.w(TAG, "Error getting FileProvider Uri for " + uriString, e);
        }
        return null;
    }
}
