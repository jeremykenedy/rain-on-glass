package com.jeremykenedy.rainonglass;

import java.util.Random;

/** Droplet positions use screen height as their unit, so shapes retain their proportions. */
final class RainPhysics {
  final float[] x, y, radius, speed, phase, wet;
  private final Random random;
  private final float aspect;
  private final int moving;
  private final float size, pace, wind;
  private final boolean gusts, condensation;
  private float time;

  RainPhysics(
      int count, float aspect, float size, float pace, String type, String direction, long seed) {
    this.random = new Random(seed);
    this.aspect = aspect;
    this.size = size * ("drizzle".equals(type) ? .65f : "streams".equals(type) ? 1.4f : 1);
    this.pace = pace;
    moving = count;
    condensation = "condensation".equals(type);
    gusts = "gusts".equals(direction);
    wind = "left".equals(direction) ? -.25f : "right".equals(direction) ? .25f : 0;
    int length = count * 3;
    x = new float[length];
    y = new float[length];
    radius = new float[length];
    speed = new float[length];
    phase = new float[length];
    wet = new float[length];
    for (int i = 0; i < length; i++) spawn(i, true);
  }

  private void spawn(int i, boolean initial) {
    x[i] = random.nextFloat() * aspect;
    y[i] = initial ? random.nextFloat() : -.02f - random.nextFloat() * .12f;
    radius[i] =
        size
            * (i < moving && !condensation
                ? .009f + random.nextFloat() * .014f
                : .0012f + random.nextFloat() * .0025f);
    phase[i] = random.nextFloat() * 6.283185f;
    speed[i] = i < moving && !condensation ? .022f + random.nextFloat() * .075f : 0;
    wet[i] = random.nextFloat();
  }

  void step(float elapsed) {
    float dt = Math.max(0, Math.min(.05f, elapsed)) * pace;
    time += dt;
    float breeze = wind + (gusts ? (float) Math.sin(time * .18f) * .32f : 0);
    for (int i = 0; i < x.length; i++) {
      if ((i >= moving || condensation) && radius[i] < .0048f * size) {
        radius[i] += dt * (condensation ? .00013f : .000025f);
        if (radius[i] > .0031f * size) speed[i] += dt * .002f;
      }
      float acceleration = Math.max(0, radius[i] - .0025f * size) * 18;
      if (condensation) acceleration *= .12f;
      if (speed[i] > 0) {
        speed[i] = Math.min(.35f, speed[i] + acceleration * dt);
        float drag = .72f + .28f * (float) Math.sin(time * 1.1f + phase[i]);
        y[i] += speed[i] * drag * dt;
        x[i] += speed[i] * (breeze + (float) Math.sin(y[i] * 75 + phase[i]) * .045f) * dt;
        wet[i] = Math.min(1, wet[i] + dt * .7f);
      }
      if (y[i] > 1.15f || x[i] < -.1f || x[i] > aspect + .1f) spawn(i, false);
    }
    // Moving drops collect nearby beads while the pool remains fixed.
    for (int i = 0; i < moving; i++) {
      if (speed[i] <= 0) continue;
      for (int j = i + 1; j < x.length; j++) {
        float contact = radius[i] + radius[j];
        if (Math.abs(x[i] - x[j]) > contact || Math.abs(y[i] - y[j]) > contact) continue;
        float dx = x[i] - x[j], dy = y[i] - y[j];
        if (dx * dx + dy * dy > contact * contact) continue;
        radius[i] =
            Math.min(.04f * size, (float) Math.sqrt(radius[i] * radius[i] + radius[j] * radius[j]));
        speed[i] = Math.min(.35f, speed[i] + .003f);
        spawn(j, false);
      }
    }
  }
}
