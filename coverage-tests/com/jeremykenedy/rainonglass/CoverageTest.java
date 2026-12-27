package com.jeremykenedy.rainonglass;

import org.junit.Test;

public final class CoverageTest {
  @Test
  public void validatesSettingResolutionAndProviderValues() {
    RainOptionsTest.main(new String[0]);
    RainPhysicsTest.main(new String[0]);
  }
}
