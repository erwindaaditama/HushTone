# Rekaman Memori Teknis: Perbaikan Crash RuntimeShader (Sebelum vs Sesudah)

Dokumen ini mencatat memori teknis komparatif antara kode **Sebelum Perbaikan** (baseline yang menyebabkan `NoClassDefFoundError: RuntimeShader` di Android 7–12 / Oppo A5s) dan kode **Sesudah Perbaikan** (isolasi kelas pembantu API 33 `@DoNotInline` dengan fallback transparan aman).

---

## 1. Ringkasan Masalah & Gejala

- **Gejala:** Aplikasi langsung *force close* saat dibuka pada perangkat Android 9 (Oppo A5s, API 28) di build Release APK / Signed Bundle.
- **Stack Trace:**
  ```text
  java.lang.NoClassDefFoundError: Failed resolution of: Landroid/graphics/RuntimeShader;
      at com.hushtone.app.ui.theme.LiquidGlassKt.LiquidGlassBlurredSurface(LiquidGlass.kt:345)
      at com.hushtone.app.ui.components.NowPlayingBarKt.PlayStopGlassCapsule(NowPlayingBar.kt:613)
      at com.hushtone.app.ui.LuminaNoiseScreenKt.LuminaNoiseScreen(...)
  ```
- **Akar Masalah:**
  Kelas `android.graphics.RuntimeShader` baru diperkenalkan pada Android 13 (API 33). Pada kode lama, meskipun pemanggilan `RuntimeShader(...)` dibungkus kondisi `if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU)`, pemanggilan tersebut berada di dalam fungsi inline Compose `remember(canAgslLens) { ... }` langsung di dalam body `LiquidGlassBlurredSurface`.
  
  Pada build Release dengan optimasi R8/D8, compiler meng-inline lambda tersebut ke dalam bytecode `LiquidGlassBlurredSurface`. Saat Dalvik/ART di Android 9 memverifikasi kelas `LiquidGlassKt` pada frame pertama, VM membaca tabel tipe dan menemukan referensi ke `Landroid/graphics/RuntimeShader;`. Karena kelas tersebut tidak ada di Android 9, ART langsung melempar `NoClassDefFoundError`.

---

## 2. Komparasi Kode: Sebelum vs Sesudah

### A. Bagian Impor di `LiquidGlass.kt`

#### Sebelum Perbaikan (Bermasalah)
```kotlin
// ❌ Mengimpor kelas framework Android 12 & 13 langsung di tingkat file
import android.graphics.RenderEffect as AndroidRenderEffect
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import androidx.annotation.RequiresApi
...
import androidx.compose.ui.graphics.asComposeRenderEffect
```
*Masalah:* Kelas `RuntimeShader` (API 33) dan `android.graphics.RenderEffect` (API 31) tercantum sebagai dependensi kelas langsung.

#### Sesudah Perbaikan (Aman)
```kotlin
// ✅ Hanya mengimpor anotasi dan kelas Compose Graphics yang aman untuk semua versi Android (API 24+)
import android.os.Build
import androidx.annotation.DoNotInline
import androidx.annotation.RequiresApi
...
import androidx.compose.ui.graphics.RenderEffect as ComposeRenderEffect
import androidx.compose.ui.graphics.asComposeRenderEffect
```
*Hasil:* Tidak ada impor langsung ke `android.graphics.RuntimeShader` maupun framework `RenderEffect` di file `LiquidGlassKt`.

---

### B. Fungsi Pembuat Efek Shader di `LiquidGlass.kt`

#### Sebelum Perbaikan (Bermasalah)
```kotlin
// ❌ Fungsi privat level file: tipe parameter RuntimeShader & return type AndroidRenderEffect
// tercemar ke dalam bytecode kelas LiquidGlassKt
@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private fun buildLiquidGlassRenderEffect(
    shader: RuntimeShader,
    size: IntSize,
    blurPx: Float,
    cornerRadiusPx: Float,
    refractionPx: Float,
    isDark: Boolean
): AndroidRenderEffect? {
    if (size.width <= 1 || size.height <= 1) return null
    shader.setFloatUniform("uSize", size.width.toFloat(), size.height.toFloat())
    shader.setFloatUniform("uCornerRadius", cornerRadiusPx.coerceAtLeast(0f))
    shader.setFloatUniform("uRefractionStrength", refractionPx.coerceAtLeast(0f))
    shader.setFloatUniform("uIsDark", if (isDark) 1f else 0f)

    val blurEffect = AndroidRenderEffect.createBlurEffect(
        blurPx.coerceAtLeast(1f),
        blurPx.coerceAtLeast(1f),
        Shader.TileMode.CLAMP
    )
    val lensEffect = AndroidRenderEffect.createRuntimeShaderEffect(shader, "content")
    return AndroidRenderEffect.createChainEffect(lensEffect, blurEffect)
}
```

#### Sesudah Perbaikan (Aman)
```kotlin
// ✅ Terisolasi di dalam objek terpisah dengan anotasi @RequiresApi(33) dan @DoNotInline
// Mengembalikan tipe Compose RenderEffect yang aman untuk semua versi Android
@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private object LiquidGlassShaderApi33 {
    private var cachedShader: android.graphics.RuntimeShader? = null

    @DoNotInline
    fun buildRenderEffect(
        shaderScript: String,
        size: IntSize,
        blurPx: Float,
        cornerRadiusPx: Float,
        refractionPx: Float,
        isDark: Boolean
    ): ComposeRenderEffect? {
        if (size.width <= 1 || size.height <= 1) return null
        val shader = cachedShader ?: android.graphics.RuntimeShader(shaderScript).also {
            cachedShader = it
        }
        shader.setFloatUniform("uSize", size.width.toFloat(), size.height.toFloat())
        shader.setFloatUniform("uCornerRadius", cornerRadiusPx.coerceAtLeast(0f))
        shader.setFloatUniform("uRefractionStrength", refractionPx.coerceAtLeast(0f))
        shader.setFloatUniform("uIsDark", if (isDark) 1f else 0f)

        val blurEffect = android.graphics.RenderEffect.createBlurEffect(
            blurPx.coerceAtLeast(1f),
            blurPx.coerceAtLeast(1f),
            android.graphics.Shader.TileMode.CLAMP
        )
        val lensEffect = android.graphics.RenderEffect.createRuntimeShaderEffect(shader, "content")
        val chain = android.graphics.RenderEffect.createChainEffect(lensEffect, blurEffect)
        return chain.asComposeRenderEffect()
    }
}
```
*Hasil:* Seluruh interaksi dengan kelas API 33 terbungkus dalam `com.hushtone.app.ui.theme.LiquidGlassShaderApi33.class`. ART di Android 9 tidak pernah memuat kelas ini saat menjalankan `LiquidGlassBlurredSurface`.

---

### C. Pemanggilan di `LiquidGlassBlurredSurface`

#### Sebelum Perbaikan (Bermasalah)
```kotlin
// ❌ Dieksekusi pada SEMUA versi Android termasuk Android 9!
val blurBackdrop = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) backdropLayer else null
val canRealBlur = blurBackdrop != null
val canAgslLens = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && blurBackdrop != null

// Crash terjadi di baris ini:
val lensShader = remember(canAgslLens) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        RuntimeShader(LIQUID_GLASS_LENS_AGSL)
    } else {
        null
    }
}
...
if (blurBackdrop != null) {
    val agslRenderEffect = remember(lensShader, ...) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && lensShader != null) {
            buildLiquidGlassRenderEffect(shader = lensShader, ...)?.asComposeRenderEffect()
        } else {
            null
        }
    }
}
```

#### Sesudah Perbaikan (Aman)
```kotlin
// ✅ Variabel lensShader dihapus sepenuhnya dari fungsi ini.
// Pengecekan TIRAMISU (API 33) dilakukan di dalam blok if (blurBackdrop != null)
val blurBackdrop = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) backdropLayer else null
val canRealBlur = blurBackdrop != null

val blurPx = with(density) { blurRadius.toPx() }
val cornerRadiusPx = with(density) { cornerRadiusHint.toPx() }
val refractionPx = with(density) { refractionStrength.toPx() }

val glassFill = surfaceFillOverride ?: if (canRealBlur) {
    lerp(Color(0x8A101012), Color(0x66FFFFFF), glass.lightProgress)
} else {
    glass.glassSurfaceElevated
}
...
Box(...) {
    if (blurBackdrop != null) {
        val agslRenderEffect: ComposeRenderEffect? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            remember(
                surfaceSize,
                blurPx,
                cornerRadiusPx,
                refractionPx,
                glass.isDark
            ) {
                LiquidGlassShaderApi33.buildRenderEffect(
                    shaderScript = LIQUID_GLASS_LENS_AGSL,
                    size = surfaceSize,
                    blurPx = blurPx,
                    cornerRadiusPx = cornerRadiusPx,
                    refractionPx = refractionPx,
                    isDark = glass.isDark
                )
            }
        } else {
            null
        }

        val backdropModifier = if (agslRenderEffect != null) {
            Modifier.matchParentSize().graphicsLayer {
                clip = true
                renderEffect = agslRenderEffect
            }
        } else {
            Modifier.matchParentSize().blur(radius = blurRadius, edgeTreatment = BlurredEdgeTreatment.Rectangle)
        }

        Box(
            modifier = backdropModifier.drawBehind {
                if (blurBackdrop.size.width > 0 && blurBackdrop.size.height > 0) {
                    val offset = manualOffsetInRoot?.invoke() ?: measuredOffset
                    translate(-offset.x, -offset.y) {
                        drawLayer(blurBackdrop)
                    }
                }
            }
        )
    }

    // Fallback bersih untuk Android < 13: background semi-transparan + specular border
    Box(
        modifier = Modifier
            .matchParentSize()
            .background(glassFill, shape)
            .background(
                brush = Brush.verticalGradient(
                    colors = listOf(highlightTop.copy(alpha = highlightTop.alpha * 0.45f), highlightBottom)
                ),
                shape = shape
            )
            .border(width = 1.dp, brush = specularRimBrush, shape = shape)
    )

    Box {
        content()
    }
}
```

---

### D. Konfigurasi `proguard-rules.pro`

#### Ditambahkan:
```proguard
# Suppress warnings for optional newer Android graphics APIs
-dontwarn android.graphics.RuntimeShader
-dontwarn android.graphics.RenderEffect
```
*Tujuan:* Mencegah R8 mengeluarkan peringatan kompilasi atau kesalahan pemangkasan kode saat memproses kelas pembantu API 33.

---

## 3. Matriks Perilaku Runtime Lintas Versi Android

| Level Android | Kondisi Runtime | Perilaku Visual | Status |
|---|---|---|---|
| **Android 7.0 – 11 (API 24–30)** *(mis. Oppo A5s)* | `blurBackdrop == null` | Permukaan semi-transparan `glassSurfaceElevated` + border specular gradient tajam (tanpa shader / tanpa hardware blur). | ✅ Stabil 100%, bebas crash |
| **Android 12 (API 31–32)** | `blurBackdrop != null`, `SDK_INT < 33` | Real-time `Modifier.blur` Compose pada backdrop layer + border specular gradient. | ✅ Stabil, hardware blur aktif |
| **Android 13+ (API 33+)** | `blurBackdrop != null`, `SDK_INT >= 33` | Efek refraksi optik AGSL `RuntimeShader` + chain blur hardware + border specular gradient. | ✅ Efek Liquid Glass penuh |

---

## 4. Verifikasi Bytecode
Pemeriksaan dengan `javap -v` pada file hasil kompilasi `LiquidGlassKt.class` memastikan:
1. Tidak ada referensi simbol `Landroid/graphics/RuntimeShader;` di dalam `LiquidGlassKt.class`.
2. Tidak ada referensi simbol `Landroid/graphics/RenderEffect;` di dalam `LiquidGlassKt.class`.
3. Keduanya hanya ada di dalam file terpisah `LiquidGlassShaderApi33.class` yang tidak pernah diakses pada runtime Android < 13.
