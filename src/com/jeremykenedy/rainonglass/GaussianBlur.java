package com.jeremykenedy.rainonglass;

import android.graphics.Bitmap;

final class GaussianBlur {
  private GaussianBlur() {}

  static Bitmap apply(Bitmap source, float pixels) {
    if (pixels <= .35f) return source.copy(Bitmap.Config.ARGB_8888, false);
    int width = Math.min(640, source.getWidth());
    int height = Math.max(1, source.getHeight() * width / source.getWidth());
    Bitmap scaled = Bitmap.createScaledBitmap(source, width, height, true);
    float sigma = pixels * width / source.getWidth();
    if (sigma < .35f)
      return scaled == source ? source.copy(Bitmap.Config.ARGB_8888, false) : scaled;
    int radius = Math.min(24, (int) Math.ceil(sigma * 3));
    float[] weights = new float[radius * 2 + 1];
    float sum = 0;
    for (int i = -radius; i <= radius; i++) {
      weights[i + radius] = (float) Math.exp(-i * i / (2 * sigma * sigma));
      sum += weights[i + radius];
    }
    for (int i = 0; i < weights.length; i++) weights[i] /= sum;
    int[] input = new int[width * height], output = new int[input.length];
    scaled.getPixels(input, 0, width, 0, 0, width, height);
    for (int pass = 0; pass < 2; pass++) {
      for (int y = 0; y < height; y++)
        for (int x = 0; x < width; x++) {
          float r = 0, g = 0, b = 0;
          for (int i = -radius; i <= radius; i++) {
            int xx = pass == 0 ? Math.min(width - 1, Math.max(0, x + i)) : x;
            int yy = pass == 1 ? Math.min(height - 1, Math.max(0, y + i)) : y;
            int color = input[yy * width + xx];
            float w = weights[i + radius];
            r += ((color >> 16) & 255) * w;
            g += ((color >> 8) & 255) * w;
            b += (color & 255) * w;
          }
          output[y * width + x] =
              0xff000000 | ((int) (r + .5f) << 16) | ((int) (g + .5f) << 8) | (int) (b + .5f);
        }
      int[] swap = input;
      input = output;
      output = swap;
    }
    Bitmap result = Bitmap.createBitmap(input, width, height, Bitmap.Config.ARGB_8888);
    if (scaled != source) scaled.recycle();
    return result;
  }
}
