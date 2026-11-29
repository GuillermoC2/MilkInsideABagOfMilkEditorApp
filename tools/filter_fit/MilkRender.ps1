<#
.SYNOPSIS
  CPU reference of the Milk palette shaders (palette_prep.frag + palette_map.frag), for quick
  offline tuning of filter defaults on a PC. No Android build needed.

.EXAMPLE
  .\MilkRender.ps1 -In cat.jpg -Out cat_inside.png -Preset inside
  .\MilkRender.ps1 -In cat.jpg -Out t.png -Preset outside -Set thresholdDark=0.3,noiseDither=0.6

.NOTES
  Keep the presets in sync with MilkInsideFilter.kt / MilkOutsideFilter.kt.
  Approximations vs. the GPU: box averages instead of mipmaps; same thresholds, dither and hash.
  Also prints the share of each palette colour, to compare with the reference images.
#>
param(
    [Parameter(Mandatory)][string]$In,
    [Parameter(Mandatory)][string]$Out,
    [ValidateSet('inside', 'outside')][string]$Preset = 'inside',
    [string[]]$Set = @(),
    [int]$MaxSide = 1280
)

$presets = @{
    inside  = @{ dark = '000000'; mid = '66001F'; light = '890092'; thresholdDark = 0.28; thresholdLight = 0.68
                 pixelSize = 6; orderedDither = 0.3; noiseDither = 0; ditherSize = 1; smooth = 0.1 }
    outside = @{ dark = '000000'; mid = '5B233C'; light = 'CB2B2B'; thresholdDark = 0.27; thresholdLight = 0.76
                 pixelSize = 0; orderedDither = 0; noiseDither = 0.45; ditherSize = 1; smooth = 0.25 }
}
$p = @{ exposure = 0; contrast = 0; gamma = 1; sharpness = 0; vignette = 0; intensity = 1 }
$presets[$Preset].GetEnumerator() | ForEach-Object { $p[$_.Key] = $_.Value }
foreach ($kv in $Set) { $k, $v = $kv.Split('='); $p[$k] = if ($v -match '^[0-9A-Fa-f]{6}$' -and $k -in 'dark','mid','light') { $v } else { [double]$v } }

Add-Type -AssemblyName System.Drawing
if (-not ('MilkCpu' -as [type])) {
Add-Type -ReferencedAssemblies System.Drawing -TypeDefinition @"
using System; using System.Drawing; using System.Drawing.Imaging; using System.Runtime.InteropServices;
public static class MilkCpu {
    static double Luma(byte r, byte g, byte b) { return (0.2126*r + 0.7152*g + 0.0722*b) / 255.0; }
    static double Bayer(int x, int y) {
        int[] m = {0,8,2,10,12,4,14,6,3,11,1,9,15,7,13,5};
        return (m[(x & 3) + (y & 3) * 4] + 0.5) / 16.0;
    }
    static double Hash(long x, long y) {
        uint qx = unchecked((uint)x * 1597334673u), qy = unchecked((uint)y * 3812015801u);
        uint n = unchecked((qx ^ qy) * 1597334673u);
        return n / 4294967296.0;
    }
    // Box blur (separable, radius r) on a w*h luminance array.
    static double[] Blur(double[] a, int w, int h, int r) {
        if (r < 1) return a;
        var t = new double[a.Length]; var o = new double[a.Length];
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) { double s = 0; int n = 0;
            for (int k = -r; k <= r; k++) { int xx = Math.Min(w-1, Math.Max(0, x+k)); s += a[y*w+xx]; n++; } t[y*w+x] = s/n; }
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) { double s = 0; int n = 0;
            for (int k = -r; k <= r; k++) { int yy = Math.Min(h-1, Math.Max(0, y+k)); s += t[yy*w+x]; n++; } o[y*w+x] = s/n; }
        return o;
    }
    public static int[] Render(string inPath, string outPath, int maxSide,
        double exposure, double contrast, double gamma, double smooth, double sharpness,
        double tDark, double tLight, int[] pal, double pixelSize, double ordered, double noise,
        double ditherSize, double vignette, double intensity) {
        var src0 = new Bitmap(inPath);
        double sc = Math.Min(1.0, (double)maxSide / Math.Max(src0.Width, src0.Height));
        int w = (int)Math.Round(src0.Width * sc), h = (int)Math.Round(src0.Height * sc);
        var src = new Bitmap(src0, w, h); src0.Dispose();
        var d = src.LockBits(new Rectangle(0,0,w,h), ImageLockMode.ReadOnly, PixelFormat.Format32bppArgb);
        var px = new byte[d.Stride*h]; Marshal.Copy(d.Scan0, px, 0, px.Length); src.UnlockBits(d);
        var lum = new double[w*h];
        for (int y=0;y<h;y++) for (int x=0;x<w;x++){int i=y*d.Stride+x*4; lum[y*w+x]=Luma(px[i+2],px[i+1],px[i]);}
        double refScale = Math.Min(w,h) / 1080.0;
        lum = Blur(lum, w, h, (int)Math.Round(smooth * 6.0 * refScale * 0.5));
        // Pixelation: block averages (like the mip level of the low-res pass)
        double req = Math.Max(1.0, pixelSize * refScale);
        int lw = Math.Max(1, (int)Math.Ceiling(w / req)), lh = Math.Max(1, (int)Math.Ceiling(h / req));
        double bx = (double)w / lw, by = (double)h / lh;
        var low = new double[lw*lh];
        for (int j=0;j<lh;j++) for (int i=0;i<lw;i++){
            int x0=(int)(i*bx), x1=Math.Max(x0+1,(int)((i+1)*bx)), y0=(int)(j*by), y1=Math.Max(y0+1,(int)((j+1)*by));
            double s=0; int n=0; for(int y=y0;y<y1&&y<h;y++) for(int x=x0;x<x1&&x<w;x++){s+=lum[y*w+x];n++;}
            low[j*lw+i]= n>0 ? s/n : 0; }
        if (sharpness > 0) { var b = Blur(low, lw, lh, Math.Max(1,(int)Math.Round(1.5*Math.Max(1.0, refScale/bx))));
            for (int k=0;k<low.Length;k++) low[k] += (low[k]-b[k]) * sharpness * 3.0; }
        for (int k=0;k<low.Length;k++){ double l = Math.Pow(Math.Max(low[k],0),2.2)*Math.Pow(2,exposure);
            l = Math.Pow(Math.Min(1,Math.Max(0,l)),1/2.2); l = Math.Min(1,Math.Max(0,(l-0.5)*Math.Pow(2,contrast*1.25)+0.5));
            low[k] = Math.Pow(l, 1/gamma); }
        var outBmp = new Bitmap(w, h, PixelFormat.Format32bppArgb);
        var od = outBmp.LockBits(new Rectangle(0,0,w,h), ImageLockMode.WriteOnly, PixelFormat.Format32bppArgb);
        var ob = new byte[od.Stride*h]; var counts = new int[3];
        double ditherPx = Math.Max(ditherSize*refScale, 1.0), orderedCell = Math.Max(bx, ditherPx);
        for (int y=0;y<h;y++) for (int x=0;x<w;x++){
            double l = low[Math.Min(lh-1,(int)(y/by))*lw + Math.Min(lw-1,(int)(x/bx))];
            double u=(x+0.5)/w-0.5, v=(y+0.5)/h-0.5, r=Math.Sqrt(u*u+v*v)*1.41421356;
            double sm = Math.Min(1,Math.Max(0,(r-0.3)/0.7)); sm = sm*sm*(3-2*sm); l *= 1 - vignette*sm;
            l += (Bayer((int)Math.Floor(x/orderedCell),(int)Math.Floor(y/orderedCell)) - 0.5) * ordered * 0.5;
            l += (Hash((long)Math.Floor(x/ditherPx)+917, (long)Math.Floor(y/ditherPx)+497) - 0.5) * noise * 0.5;
            int idx = l < tDark ? 0 : (l < tLight ? 1 : 2); counts[idx]++;
            int c = pal[idx]; int i = y*od.Stride+x*4, si = y*d.Stride+x*4;
            ob[i+2]=(byte)Math.Round(px[si+2]+(((c>>16)&255)-px[si+2])*intensity);
            ob[i+1]=(byte)Math.Round(px[si+1]+(((c>>8)&255)-px[si+1])*intensity);
            ob[i]  =(byte)Math.Round(px[si]  +((c&255)-px[si])*intensity); ob[i+3]=255; }
        Marshal.Copy(ob,0,od.Scan0,ob.Length); outBmp.UnlockBits(od);
        outBmp.Save(outPath, ImageFormat.Png); outBmp.Dispose(); src.Dispose();
        return counts;
    }
}
"@
}

$pal = [int[]]@([Convert]::ToInt32($p.dark, 16), [Convert]::ToInt32($p.mid, 16), [Convert]::ToInt32($p.light, 16))
$c = [MilkCpu]::Render((Resolve-Path $In).Path, $Out, $MaxSide, $p.exposure, $p.contrast, $p.gamma, $p.smooth,
    $p.sharpness, $p.thresholdDark, $p.thresholdLight, $pal, $p.pixelSize, $p.orderedDither, $p.noiseDither,
    $p.ditherSize, $p.vignette, $p.intensity)
$t = ($c | Measure-Object -Sum).Sum
"{0} [{1}]  dark {2:P1}  mid {3:P1}  light {4:P1}" -f (Split-Path $In -Leaf), $Preset, ($c[0]/$t), ($c[1]/$t), ($c[2]/$t)
