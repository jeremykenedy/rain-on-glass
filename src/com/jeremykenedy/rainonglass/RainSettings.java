package com.jeremykenedy.rainonglass;

public final class RainSettings {
  private RainSettings() {}

  public static final String[][] OPTIONS = {
    {
      "rain_type",
      "Rain type",
      "shower",
      "drizzle|shower|storm|streams|condensation",
      "Drizzle|Shower|Storm|Runoff streams|Condensation"
    },
    {
      "glass",
      "Glass material",
      "clear",
      "clear|frosted|smoked|ribbed",
      "Clear|Frosted|Smoked|Reeded"
    },
    {
      "blur",
      "Gaussian background blur",
      "legacy",
      "legacy|none|light|medium|strong|dreamy",
      "Use saved focus|None|Light|Medium|Strong|Dreamy"
    },
    {
      "wind",
      "Rain direction",
      "calm",
      "calm|left|right|gusts",
      "Vertical|Wind from right|Wind from left|Changing gusts"
    },
    {"bead_size", "Drop size", "medium", "small|medium|large", "Small|Medium|Large"},
    {"trails", "Runoff trails", "natural", "off|short|natural|long", "Off|Short|Natural|Long"},
    {"refraction", "Water refraction", "natural", "subtle|natural|strong", "Subtle|Natural|Strong"},
    {"exposure", "Scene brightness", "normal", "dim|normal|bright", "Dim|Normal|Bright"},
    {
      "color",
      "Window color",
      "neutral",
      "neutral|cool|warm|mono",
      "Neutral|Cool blue|Warm amber|Black and white"
    },
    {"frame_rate", "Frame rate", "30", "24|30|60", "24 fps|30 fps|60 fps"}
  };

  public static boolean supports(String key, String value) {
    for (String[] row : OPTIONS) {
      if (!row[0].equals(key)) continue;
      for (String choice : row[3].split("\\|")) if (choice.equals(value)) return true;
      return false;
    }
    return false;
  }
}
