from pathlib import Path
import subprocess
import tempfile
import unittest

ROOT = Path(__file__).resolve().parents[1]


class GaussianBlurChecks(unittest.TestCase):
    def test_preserves_solid_colors_and_symmetric_impulses(self):
        with tempfile.TemporaryDirectory() as temp:
            folder = Path(temp)
            bitmap = folder / 'Bitmap.java'
            bitmap.write_text('''package android.graphics;
public class Bitmap {
 public enum Config { ARGB_8888 }
 private final int width,height; private final int[] pixels;
 private Bitmap(int[] pixels,int width,int height){this.pixels=pixels.clone();this.width=width;this.height=height;}
 public int getWidth(){return width;} public int getHeight(){return height;}
 public static Bitmap createBitmap(int[] p,int w,int h,Config c){return new Bitmap(p,w,h);}
 public static Bitmap createScaledBitmap(Bitmap b,int w,int h,boolean filter){if(w!=b.width||h!=b.height)throw new AssertionError();return b;}
 public Bitmap copy(Config c,boolean mutable){return new Bitmap(pixels,width,height);}
 public void recycle(){}
 public void getPixels(int[] out,int offset,int stride,int x,int y,int w,int h){for(int row=0;row<h;row++) System.arraycopy(pixels,(y+row)*width+x,out,offset+row*stride,w);}
}''')
            check = folder / 'BlurTest.java'
            check.write_text('''package com.jeremykenedy.rainonglass;
import android.graphics.Bitmap;
public class BlurTest {
 public static void main(String[] args){
  int[] p=new int[225]; java.util.Arrays.fill(p,0xff284660);
  Bitmap b=Bitmap.createBitmap(p,15,15,Bitmap.Config.ARGB_8888);
  Bitmap out=GaussianBlur.apply(b,3);int[] result=new int[225];out.getPixels(result,0,15,0,0,15,15);
  assert java.util.Arrays.equals(p,result):"Solid background shifted color";
  java.util.Arrays.fill(p,0xff000000);p[112]=0xffffffff;
  out=GaussianBlur.apply(Bitmap.createBitmap(p,15,15,Bitmap.Config.ARGB_8888),2);out.getPixels(result,0,15,0,0,15,15);
  assert result[112]!=p[112] && (result[112]&255)>(result[111]&255):"Impulse not softened";
  assert result[111]==result[113] && result[111]==result[97]:"Kernel not symmetric";
  Bitmap original=Bitmap.createBitmap(new int[1600],800,2,Bitmap.Config.ARGB_8888);
  assert GaussianBlur.apply(original,0).getWidth()==800:"None reduced image resolution";
 }
}''')
            subprocess.run(['javac', '-d', temp, bitmap, check,
                            ROOT / 'src/com/jeremykenedy/rainonglass/GaussianBlur.java'], check=True)
            subprocess.run(['java', '-ea', '-cp', temp,
                            'com.jeremykenedy.rainonglass.BlurTest'], check=True)
