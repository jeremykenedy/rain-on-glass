# Configuration

Open Rain on Glass from the Android TV app list or device screensaver settings. Select Preview animation to see the current effect. Settings are stored locally and take effect when the next preview or dream starts.

| Key | Type | Values | Default |
|---|---|---|---|
| `background` | choice | `night`, `overcast`, `random` | `night` |
| `density` | choice | `few`, `handful`, `many`, `heavy`, `downpour`, `random` | `handful` |
| `motion` | choice | `slow`, `steady`, `fast`, `random` | `steady` |
| `city_glow` | choice | `off`, `on`, `random` | `on` |
| `focus` | choice | `soft`, `crisp`, `random` | `soft` |
| `randomize_all` | boolean | `true`, `false` | `false` |

| `rain_type` | choice | `drizzle`, `shower`, `storm`, `streams`, `condensation` | `shower` |
| `glass` | choice | `clear`, `frosted`, `smoked`, `ribbed` | `clear` |
| `blur` | choice | `legacy`, `none`, `light`, `medium`, `strong`, `dreamy` | `legacy` |
| `wind` | choice | `calm`, `left`, `right`, `gusts` | `calm` |
| `bead_size` | choice | `small`, `medium`, `large` | `medium` |
| `trails` | choice | `off`, `short`, `natural`, `long` | `natural` |
| `refraction` | choice | `subtle`, `natural`, `strong` | `natural` |
| `exposure` | choice | `dim`, `normal`, `bright` | `normal` |
| `color` | choice | `neutral`, `cool`, `warm`, `mono` | `neutral` |
| `frame_rate` | choice | `24`, `30`, `60` | `30` |

The original lighting, density, motion, glow and focus choices accept Random. Randomize all affects those five original controls. The added controls remain at their selected values.

## Rain and glass

Drizzle uses smaller slower drops. Shower combines sliding drops with stationary beads. Storm accelerates runoff. Streams adds larger drops and extended trails when the trail control is Natural. Condensation grows small beads that slowly release. Drops accelerate, collect other drops and restart outside the frame. Wind can lean left or right or change direction gradually.

Clear glass preserves the scene. Frosted glass adds diffusion and surface texture. Smoked glass darkens and cools the view. Reeded glass distorts the background through narrow vertical ridges. Glass does not change the selected picture.

Gaussian blur is computed once when the scene opens, in two passes at a maximum width of 640 pixels. Light, Medium, Strong and Dreamy use nominal full image radii of 3, 8, 16 and 32 pixels. None leaves the background sharp. Use saved focus follows the original Glass focus option, using 4 pixels of diffusion for Soft or 1.5 pixels for Crisp. Frosted glass enforces at least Strong diffusion. Blur changes do not alter the sharp image sampled through the droplets.

## Custom backgrounds

Choose **Choose your own background** and select an image with the TV file picker. Files must be readable images smaller than 16 MB. The app downsamples large images and keeps a private JPEG copy. Backgrounds are cropped to fill the screen while keeping their proportions. The next preview or dream uses the picture. **Use bundled background** removes the custom picture and restores the selected night or overcast scene.

On TVs without a file picker, copy an image named `background.jpg` into `/sdcard/Android/data/com.jeremykenedy.rainonglass/files/`. It takes effect when the next scene starts. A privately imported picture takes priority over this file. Corrupt or oversized files fall back to the bundled scene. Custom pictures stay on the TV and are not included in the provider settings export.

## Performance

30 fps remains the default. Choose 24 fps for lower power use, or try 60 fps for smoother motion where the TV supports it. This is a requested frame rate, and actual presentation speed depends on the device. Droplet and vertex buffers have fixed sizes. A long pause advances the simulation by at most 50 ms on its next frame.

## Host application interface

The provider authority is `com.jeremykenedy.rainonglass.settings`.

- `content://com.jeremykenedy.rainonglass.settings/schema` returns columns `key`, `title`, `type`, `default`, `choices`, and `randomAllowed`.
- `content://com.jeremykenedy.rainonglass.settings/settings` returns current `key` and `value` rows. Update a row by calling `ContentResolver.update` with a `ContentValues` object containing `key` and `value`.

Only values in the schema are accepted. The master boolean accepts the literal strings `true` and `false`. A client should show the schema choices directly rather than infer its own controls.
