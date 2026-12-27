package com.jeremykenedy.rainonglass;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.opengl.GLES20;
import android.opengl.GLSurfaceView;
import android.opengl.GLUtils;
import android.os.SystemClock;
import android.preference.PreferenceManager;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import java.util.Random;
import javax.microedition.khronos.egl.EGLConfig;
import javax.microedition.khronos.opengles.GL10;

final class RainSceneView extends GLSurfaceView {
  private boolean running;
  private final long frameInterval;
  private final Runnable frame =
      new Runnable() {
        @Override
        public void run() {
          if (running) {
            requestRender();
            postDelayed(this, frameInterval);
          }
        }
      };

  RainSceneView(Context context) {
    super(context);
    SharedPreferences preferences = PreferenceManager.getDefaultSharedPreferences(context);
    RainOptions options =
        RainOptions.resolve(
            preferences.getString("background", "night"),
            preferences.getString("density", "handful"),
            preferences.getString("motion", "steady"),
            preferences.getString("city_glow", "on"),
            preferences.getString("focus", "soft"),
            preferences.getBoolean("randomize_all", false),
            new Random());
    String rate = preferences.getString("frame_rate", "30");
    frameInterval = "60".equals(rate) ? 16 : "24".equals(rate) ? 41 : 33;
    setEGLContextClientVersion(2);
    setEGLConfigChooser(8, 8, 8, 0, 0, 0);
    setPreserveEGLContextOnPause(true);
    setRenderer(new RainRenderer(context, options));
    setRenderMode(RENDERMODE_WHEN_DIRTY);
  }

  void start() {
    if (running) return;
    running = true;
    onResume();
    post(frame);
  }

  void stop() {
    if (!running) return;
    running = false;
    removeCallbacks(frame);
    onPause();
  }

  private static final class RainRenderer implements GLSurfaceView.Renderer {
    private final Context context;
    private final RainOptions options;
    private final FloatBuffer screen =
        buffer(new float[] {-1, -1, 1, -1, -1, 1, -1, 1, 1, -1, 1, 1});
    private final FloatBuffer drops;
    private final int count;
    private final SharedPreferences preferences;
    private RainPhysics physics;
    private long lastFrame;
    private final float dropScale;
    private final float trailLength;
    private final float refraction;
    private final float exposure;
    private final int material;
    private final int color;
    private final float blur;
    private int backgroundProgram;
    private int dropProgram;
    private int sharpTexture;
    private int softTexture;
    private int dropBuffer;
    private int width;
    private int height;
    private long started;

    RainRenderer(Context context, RainOptions options) {
      this.context = context.getApplicationContext();
      this.options = options;
      preferences = PreferenceManager.getDefaultSharedPreferences(context);
      String size = preferences.getString("bead_size", "medium");
      dropScale = "small".equals(size) ? .65f : "large".equals(size) ? 1.5f : 1;
      String trails = preferences.getString("trails", "natural");
      boolean streams = "streams".equals(preferences.getString("rain_type", "shower"));
      trailLength =
          "off".equals(trails)
              ? 1.1f
              : "short".equals(trails) ? 2.5f : "long".equals(trails) ? 11 : streams ? 9 : 5;
      String ref = preferences.getString("refraction", "natural");
      refraction = "subtle".equals(ref) ? 3 : "strong".equals(ref) ? 13 : 7;
      String exp = preferences.getString("exposure", "normal");
      exposure = "dim".equals(exp) ? .63f : "bright".equals(exp) ? 1.3f : 1;
      String glass = preferences.getString("glass", "clear");
      material =
          "frosted".equals(glass) ? 1 : "smoked".equals(glass) ? 2 : "ribbed".equals(glass) ? 3 : 0;
      String tint = preferences.getString("color", "neutral");
      color = "cool".equals(tint) ? 1 : "warm".equals(tint) ? 2 : "mono".equals(tint) ? 3 : 0;
      String focus = preferences.getString("blur", "legacy");
      blur =
          "none".equals(focus)
              ? 0
              : "light".equals(focus)
                  ? 3
                  : "medium".equals(focus)
                      ? 8
                      : "strong".equals(focus)
                          ? 16
                          : "dreamy".equals(focus) ? 32 : options.sharp ? 1.5f : 4;
      count = options.drops * 3 * 6;
      drops =
          ByteBuffer.allocateDirect(count * 8 * 4).order(ByteOrder.nativeOrder()).asFloatBuffer();
    }

    private void updateDrops(float elapsed) {
      physics.step(elapsed);
      drops.position(0);
      int[] cornersX = {-1, 1, -1, -1, 1, 1};
      int[] cornersY = {-1, -1, 1, 1, -1, 1};
      for (int i = 0; i < physics.x.length; i++) {
        float trail = 1.1f + Math.min(1, physics.speed[i] * 9) * (trailLength - 1.1f);
        for (int c = 0; c < 6; c++) {
          drops.put(cornersX[c]).put(cornersY[c] > 0 ? trail : -1.3f);
          drops.put(physics.x[i]).put(physics.y[i]).put(physics.radius[i]).put(physics.speed[i]);
          drops.put(physics.phase[i]).put(trail);
        }
      }
      drops.position(0);
      GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, dropBuffer);
      GLES20.glBufferSubData(GLES20.GL_ARRAY_BUFFER, 0, drops.capacity() * 4, drops);
    }

    @Override
    public void onSurfaceCreated(GL10 unused, EGLConfig config) {
      backgroundProgram = program(SCREEN_VERTEX, BACKGROUND_FRAGMENT);
      dropProgram = program(DROP_VERTEX, DROP_FRAGMENT);
      Bitmap original = background();
      float aspect =
          (float) context.getResources().getDisplayMetrics().widthPixels
              / Math.max(1, context.getResources().getDisplayMetrics().heightPixels);
      int targetWidth = Math.min(1920, Math.max(original.getWidth(), original.getHeight()));
      int targetHeight = Math.max(1, Math.round(targetWidth / aspect));
      Bitmap background = Bitmap.createBitmap(targetWidth, targetHeight, Bitmap.Config.ARGB_8888);
      android.graphics.Canvas plate = new android.graphics.Canvas(background);
      float fill =
          Math.max(
              (float) targetWidth / original.getWidth(),
              (float) targetHeight / original.getHeight());
      float drawWidth = original.getWidth() * fill, drawHeight = original.getHeight() * fill;
      plate.drawBitmap(
          original,
          null,
          new android.graphics.RectF(
              (targetWidth - drawWidth) / 2,
              (targetHeight - drawHeight) / 2,
              (targetWidth + drawWidth) / 2,
              (targetHeight + drawHeight) / 2),
          new android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG));
      original.recycle();
      Bitmap soft = GaussianBlur.apply(background, material == 1 ? Math.max(16, blur) : blur);
      sharpTexture = texture(background);
      softTexture = texture(soft);
      int[] ids = new int[1];
      GLES20.glGenBuffers(1, ids, 0);
      dropBuffer = ids[0];
      GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, dropBuffer);
      GLES20.glBufferData(
          GLES20.GL_ARRAY_BUFFER, drops.capacity() * 4, drops, GLES20.GL_DYNAMIC_DRAW);
      GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0);
      started = SystemClock.uptimeMillis();
    }

    @Override
    public void onSurfaceChanged(GL10 unused, int width, int height) {
      this.width = width;
      this.height = Math.max(1, height);
      GLES20.glViewport(0, 0, width, height);
      String type = preferences.getString("rain_type", "shower");
      float pace =
          "drizzle".equals(type)
              ? .6f
              : "storm".equals(type) ? 1.6f : "streams".equals(type) ? 1.2f : 1;
      physics =
          new RainPhysics(
              options.drops,
              (float) width / this.height,
              dropScale,
              options.speed * pace,
              type,
              preferences.getString("wind", "calm"),
              System.nanoTime());
      lastFrame = SystemClock.uptimeMillis();
    }

    @Override
    public void onDrawFrame(GL10 unused) {
      long now = SystemClock.uptimeMillis();
      float time = (now - started) * .001f;
      updateDrops((now - lastFrame) * .001f);
      lastFrame = now;
      GLES20.glDisable(GLES20.GL_DEPTH_TEST);
      GLES20.glDisable(GLES20.GL_BLEND);
      GLES20.glUseProgram(backgroundProgram);
      GLES20.glActiveTexture(GLES20.GL_TEXTURE0);
      GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, softTexture);
      GLES20.glUniform1i(GLES20.glGetUniformLocation(backgroundProgram, "uTexture"), 0);
      GLES20.glUniform1f(
          GLES20.glGetUniformLocation(backgroundProgram, "uGlow"), options.glow ? 1 : 0);
      GLES20.glUniform1f(GLES20.glGetUniformLocation(backgroundProgram, "uMaterial"), material);
      GLES20.glUniform2f(
          GLES20.glGetUniformLocation(backgroundProgram, "uResolution"), width, height);
      appearance(backgroundProgram);
      int position = GLES20.glGetAttribLocation(backgroundProgram, "aPosition");
      GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0);
      screen.position(0);
      GLES20.glEnableVertexAttribArray(position);
      GLES20.glVertexAttribPointer(position, 2, GLES20.GL_FLOAT, false, 0, screen);
      GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, 6);
      GLES20.glDisableVertexAttribArray(position);

      GLES20.glUseProgram(dropProgram);
      GLES20.glEnable(GLES20.GL_BLEND);
      GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA);
      GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, sharpTexture);
      GLES20.glUniform1i(GLES20.glGetUniformLocation(dropProgram, "uTexture"), 0);
      GLES20.glActiveTexture(GLES20.GL_TEXTURE1);
      GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, softTexture);
      GLES20.glUniform1i(GLES20.glGetUniformLocation(dropProgram, "uBlur"), 1);
      GLES20.glActiveTexture(GLES20.GL_TEXTURE0);
      GLES20.glUniform2f(GLES20.glGetUniformLocation(dropProgram, "uResolution"), width, height);
      appearance(dropProgram);
      GLES20.glUniform1f(GLES20.glGetUniformLocation(dropProgram, "uRefraction"), refraction);
      GLES20.glUniform1f(GLES20.glGetUniformLocation(dropProgram, "uTime"), time);
      GLES20.glUniform1f(GLES20.glGetUniformLocation(dropProgram, "uSpeed"), options.speed);
      GLES20.glUniform1f(GLES20.glGetUniformLocation(dropProgram, "uSharp"), options.sharp ? 1 : 0);
      GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, dropBuffer);
      attribute("aCorner", 2, 0);
      attribute("aDrop", 4, 2);
      attribute("aDetail", 2, 6);
      GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, count);
      GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0);
    }

    private void attribute(String name, int size, int offset) {
      int location = GLES20.glGetAttribLocation(dropProgram, name);
      GLES20.glEnableVertexAttribArray(location);
      GLES20.glVertexAttribPointer(location, size, GLES20.GL_FLOAT, false, 32, offset * 4);
    }

    private void appearance(int program) {
      GLES20.glUniform1f(GLES20.glGetUniformLocation(program, "uExposure"), exposure);
      GLES20.glUniform1f(GLES20.glGetUniformLocation(program, "uColor"), color);
    }

    private Bitmap background() {
      java.io.File external = context.getExternalFilesDir(null);
      java.io.File[] candidates = {
        new java.io.File(context.getFilesDir(), "background.jpg"),
        external == null ? null : new java.io.File(external, "background.jpg")
      };
      for (java.io.File file : candidates) {
        if (file == null || !file.isFile() || file.length() > 16 * 1024 * 1024) continue;
        BitmapFactory.Options info = new BitmapFactory.Options();
        info.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(file.toString(), info);
        if (info.outWidth < 1
            || info.outHeight < 1
            || info.outWidth > 16000
            || info.outHeight > 16000) continue;
        info.inSampleSize = 1;
        while (Math.max(info.outWidth, info.outHeight) / info.inSampleSize > 1920)
          info.inSampleSize *= 2;
        info.inJustDecodeBounds = false;
        Bitmap loaded = BitmapFactory.decodeFile(file.toString(), info);
        if (loaded != null) return loaded;
      }
      BitmapFactory.Options decode = new BitmapFactory.Options();
      decode.inScaled = false;
      return BitmapFactory.decodeResource(
          context.getResources(),
          options.light ? R.drawable.window_overcast : R.drawable.window_night,
          decode);
    }

    private int texture(Bitmap bitmap) {
      if (bitmap == null) throw new IllegalStateException("Missing window background");
      int[] ids = new int[1];
      GLES20.glGenTextures(1, ids, 0);
      GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, ids[0]);
      GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR);
      GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR);
      GLES20.glTexParameteri(
          GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE);
      GLES20.glTexParameteri(
          GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE);
      GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bitmap, 0);
      bitmap.recycle();
      return ids[0];
    }

    private static FloatBuffer buffer(float[] values) {
      FloatBuffer result =
          ByteBuffer.allocateDirect(values.length * 4)
              .order(ByteOrder.nativeOrder())
              .asFloatBuffer();
      result.put(values).position(0);
      return result;
    }

    private static int program(String vertex, String fragment) {
      int program = GLES20.glCreateProgram();
      int v = shader(GLES20.GL_VERTEX_SHADER, vertex);
      int f = shader(GLES20.GL_FRAGMENT_SHADER, fragment);
      GLES20.glAttachShader(program, v);
      GLES20.glAttachShader(program, f);
      GLES20.glLinkProgram(program);
      int[] status = new int[1];
      GLES20.glGetProgramiv(program, GLES20.GL_LINK_STATUS, status, 0);
      if (status[0] == 0) throw new IllegalStateException(GLES20.glGetProgramInfoLog(program));
      GLES20.glDeleteShader(v);
      GLES20.glDeleteShader(f);
      return program;
    }

    private static int shader(int type, String source) {
      int shader = GLES20.glCreateShader(type);
      GLES20.glShaderSource(shader, source);
      GLES20.glCompileShader(shader);
      int[] status = new int[1];
      GLES20.glGetShaderiv(shader, GLES20.GL_COMPILE_STATUS, status, 0);
      if (status[0] == 0) throw new IllegalStateException(GLES20.glGetShaderInfoLog(shader));
      return shader;
    }

    private static final String SCREEN_VERTEX =
        "precision mediump float;attribute vec2 aPosition;varying vec2 vUv;void main(){vUv=vec2(aPosition.x*.5+.5,.5-aPosition.y*.5);gl_Position=vec4(aPosition,0.,1.);}";
    private static final String BACKGROUND_FRAGMENT =
        "precision mediump float;uniform sampler2D uTexture;uniform float uGlow,uMaterial,uExposure,uColor;uniform vec2 uResolution;varying vec2 vUv;"
            + "void main(){vec2 uv=vUv;float grain=fract(sin(dot(floor(gl_FragCoord.xy),vec2(12.9898,78.233)))*43758.5);"
            + "if(uMaterial>2.5)uv.x+=sin(vUv.x*170.)*.004;else if(uMaterial>.5&&uMaterial<1.5)uv+=vec2(grain-.5)*.003;"
            + "vec3 c=texture2D(uTexture,uv).rgb;float light=max(c.r,max(c.g,c.b));c+=c*smoothstep(.45,.9,light)*uGlow*.16;"
            + "if(uMaterial>1.5&&uMaterial<2.5)c*=vec3(.58,.67,.7);"
            + "if(uColor>2.5)c=vec3(dot(c,vec3(.2126,.7152,.0722)));else if(uColor>1.5)c*=vec3(1.18,1.,.78);else if(uColor>.5)c*=vec3(.76,1.,1.2);"
            + "float vignette=1.-.18*dot(vUv-.5,vUv-.5);gl_FragColor=vec4(c*uExposure*vignette,1.);}";
    private static final String DROP_VERTEX =
        "precision highp float;attribute vec2 aCorner,aDetail;attribute vec4 aDrop;uniform mediump vec2 uResolution;uniform float uTime,uSpeed;"
            + "varying mediump vec2 vLocal;varying mediump float vRadius,vPhase,vTrail;void main(){"
            + "vec2 uv=vec2(aDrop.x*uResolution.y/uResolution.x,aDrop.y)+vec2(aCorner.x*uResolution.y/uResolution.x,-aCorner.y)*aDrop.z;"
            + "gl_Position=vec4(uv.x*2.-1.,1.-uv.y*2.,0.,1.);vLocal=aCorner;vRadius=aDrop.z;vPhase=aDetail.x;vTrail=aDetail.y;}";
    private static final String DROP_FRAGMENT =
        "precision mediump float;uniform sampler2D uTexture,uBlur;uniform vec2 uResolution;uniform float uSharp,uRefraction,uExposure,uColor;"
            + "varying vec2 vLocal;varying float vRadius,vPhase,vTrail;void main(){"
            + "vec2 uv=vec2(gl_FragCoord.x/uResolution.x,1.-gl_FragCoord.y/uResolution.y);"
            + "vec2 p=vLocal;float neck=.89-.13*smoothstep(-.8,.8,p.y);vec2 q=vec2(p.x/neck,(p.y+.12)/1.13);"
            + "float r=length(q);float head=1.-smoothstep(.89+uSharp*.055,1.,r);"
            + "float bend=sin(p.y*2.8+vPhase)*.10;float streak=1.-smoothstep(.11,.24,abs(p.x+bend));"
            + "streak*=smoothstep(.65,1.2,p.y)*(1.-smoothstep(1.,vTrail,p.y))*.58;"
            + "float alpha=max(head,streak);if(alpha<.01)discard;"
            + "vec2 normal=q*sqrt(max(0.,1.-min(r*r,1.)));"
            + "vec2 refract=vec2(normal.x*uResolution.y/uResolution.x,-normal.y)*vRadius*uRefraction;"
            + "if(head<.05)refract=vec2((p.x+bend)*vRadius*.6,0.);"
            + "vec3 c=texture2D(uTexture,clamp(uv+refract,vec2(.001),vec2(.999))).rgb;"
            + "c=mix(texture2D(uBlur,uv+refract*.35).rgb,c,.76);float rim=pow(min(r,1.),7.)*.18*head;"
            + "float highlight=exp(-dot(q-vec2(-.32,.48),q-vec2(-.32,.48))*70.);"
            + "float lip=exp(-dot(q-vec2(.08,-.72),q-vec2(.08,-.72))*35.)*.42;"
            + "float edge=pow(max(0.,dot(normalize(q+vec2(.0001)),normalize(vec2(-.6,.8)))),12.)*smoothstep(.65,.93,r)*(1.-smoothstep(.93,1.,r));c=c*(1.-rim)+vec3(.85,.93,1.)*(highlight*.92+lip*.52+edge*.8);"
            + "float meniscus=smoothstep(.77,.93,r)*(1.-smoothstep(.93,1.,r))*head;"
            + "c+=vec3(.43,.57,.66)*meniscus*.28;"
            + "if(head<.1)c+=vec3(.12,.19,.23)*streak;"
            + "if(uColor>2.5)c=vec3(dot(c,vec3(.2126,.7152,.0722)));else if(uColor>1.5)c*=vec3(1.18,1.,.78);else if(uColor>.5)c*=vec3(.76,1.,1.2);gl_FragColor=vec4(c*uExposure,alpha);}";
  }
}
