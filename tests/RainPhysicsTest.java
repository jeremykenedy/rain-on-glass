package com.jeremykenedy.rainonglass;

public final class RainPhysicsTest {
  static void check(boolean ok, String message) {
    if (!ok) throw new AssertionError(message);
  }

  public static void main(String[] args) {
    for (String[] setting : RainSettings.OPTIONS) {
      check(SettingsValues.isSupported(setting[0], setting[2]), "Missing default");
      for (String value : setting[3].split("\\|"))
        check(SettingsValues.isSupported(setting[0], value), "Unsupported menu choice");
      check(!SettingsValues.isSupported(setting[0], "invalid"), "Invalid setting accepted");
    }
    check(!RainSettings.supports("missing", "missing"), "Unknown setting accepted");
    for (String type : new String[] {"drizzle", "shower", "storm", "streams", "condensation"}) {
      for (String direction : new String[] {"calm", "left", "right", "gusts"}) {
        RainPhysics drops = new RainPhysics(220, 16f / 9, 1.5f, 1, type, direction, 23L);
        int count = drops.x.length;
        float first = drops.y[0];
        for (int frame = 0; frame < 300; frame++) drops.step(1f / 30);
        check(drops.x.length == count, "Pool grew during animation");
        for (int i = 0; i < count; i++) {
          check(!Float.isNaN(drops.x[i]) && drops.radius[i] > 0, "Invalid geometry");
          check(drops.y[i] >= -.141f && drops.y[i] <= 1.151f, "Drop escaped restart bounds");
          check(drops.radius[i] <= .0841f && drops.speed[i] <= .3501f, "Unbounded merged drop");
        }
        check(drops.y[0] != first || "condensation".equals(type), "Rain stopped moving");
        drops.step(-1);
        drops.step(2);
      }
    }
    RainPhysics merge = new RainPhysics(2, 16f / 9, 1, 1, "shower", "calm", 3);
    merge.x[0] = merge.x[1] = .5f;
    merge.y[0] = merge.y[1] = .5f;
    merge.radius[0] = merge.radius[1] = .01f;
    merge.step(.01f);
    check(
        merge.radius[0] > .013f && merge.y[1] < 0,
        "Collision did not merge and restart collected drop");
    RainPhysics dew = new RainPhysics(3, 16f / 9, 1, 1, "condensation", "calm", 19);
    check(dew.radius[0] < .004f, "Condensation started with oversized drops");
    dew.radius[0] = .0049f;
    dew.radius[3] = .0032f;
    dew.speed[3] = 0;
    dew.step(.05f);
    check(dew.speed[3] > 0, "Condensation never released a bead");
    dew.x[0] = -.2f;
    dew.x[1] = 2;
    dew.y[2] = 2;
    dew.step(.05f);
    check(dew.y[0] < 0 && dew.y[1] < 0 && dew.y[2] < 0, "Offscreen drops did not restart");
    RainPhysics bead = new RainPhysics(1, 16f / 9, 1, 1, "shower", "calm", 19);
    bead.radius[1] = .0049f;
    bead.radius[2] = .0032f;
    bead.step(.05f);
    check(bead.speed[2] > 0, "Growing beads stayed pinned");
    RainPhysics pause = new RainPhysics(2, 16f / 9, 1, 1, "shower", "calm", 3);
    RainPhysics single = new RainPhysics(2, 16f / 9, 1, 1, "shower", "calm", 3);
    pause.step(200);
    single.step(.05f);
    check(pause.y[0] == single.y[0], "Long pause caused teleport");
    System.out.println(
        "Rain motion, collisions, long frames, bounded memory and all menu choices passed.");
  }
}
