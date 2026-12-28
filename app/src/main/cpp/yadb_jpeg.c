#include <jni.h>
#include <stdint.h>
#include <stdlib.h>
#include <string.h>
#include <turbojpeg.h>

// 把 ImageReader 的 RGBA_8888 原始缓冲（可能带 rowPadding）按 rotation 摆正后，
// 用 libjpeg-turbo 编码成 JPEG 字节数组返回。
JNIEXPORT jbyteArray JNICALL
Java_com_ysbing_yadb_screenshot_Screenshot_compressJpeg(
        JNIEnv *env, jclass clazz, jobject buffer,
        jint width, jint height, jint rowStride, jint rotation, jint quality) {
    const uint8_t *src = (*env)->GetDirectBufferAddress(env, buffer);
    if (src == NULL || width <= 0 || height <= 0) {
        return NULL;
    }

    int rotated = (rotation == 1 || rotation == 3);
    int outWidth = rotated ? height : width;
    int outHeight = rotated ? width : height;
    uint8_t *pixels = malloc((size_t) outWidth * outHeight * 4);
    if (pixels == NULL) {
        return NULL;
    }

    for (int y = 0; y < outHeight; ++y) {
        uint8_t *dstRow = pixels + (size_t) y * outWidth * 4;
        for (int x = 0; x < outWidth; ++x) {
            int sx, sy;
            switch (rotation) {
                case 1: // 270°：out(x,y) = in(width-1-y, x)
                    sx = width - 1 - y;
                    sy = x;
                    break;
                case 2: // 180°
                    sx = width - 1 - x;
                    sy = height - 1 - y;
                    break;
                case 3: // 90°：out(x,y) = in(y, height-1-x)
                    sx = y;
                    sy = height - 1 - x;
                    break;
                default:
                    sx = x;
                    sy = y;
                    break;
            }
            memcpy(dstRow + (size_t) x * 4, src + (size_t) sy * rowStride + (size_t) sx * 4, 4);
        }
    }

    tjhandle handle = tjInitCompress();
    if (handle == NULL) {
        free(pixels);
        return NULL;
    }
    unsigned char *jpegBuf = NULL;
    unsigned long jpegSize = 0;
    int rc = tjCompress2(handle, pixels, outWidth, outWidth * 4, outHeight, TJPF_RGBA,
                         &jpegBuf, &jpegSize, TJSAMP_420, quality, TJFLAG_ACCURATEDCT);
    tjDestroy(handle);
    free(pixels);
    if (rc != 0) {
        free(jpegBuf);
        return NULL;
    }

    jbyteArray result = (*env)->NewByteArray(env, (jsize) jpegSize);
    if (result != NULL) {
        (*env)->SetByteArrayRegion(env, result, 0, (jsize) jpegSize, (const jbyte *) jpegBuf);
    }
    free(jpegBuf);
    return result;
}
