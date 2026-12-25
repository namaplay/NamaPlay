# Fonts

NamaPlay bundles Persian and English font families in
`app/src/main/res/font/`, alongside the system default. The selected
family applies to the app interface and to subtitle text, following
the active app language.

## Bundled families

Persian:

| Family | Weights included |
| --- | --- |
| Vazirmatn | Thin, ExtraLight, Light, Regular, Medium, SemiBold, Bold, ExtraBold, Black |
| Sahel | Light, Regular, SemiBold, Bold |
| Samim | Regular, Medium, Bold |
| Shabnam | Light, Regular, Medium, Bold |
| Gandom | Regular |

English:

| Family | Weights included |
| --- | --- |
| Inter | Regular, Medium, SemiBold, Bold |
| Poppins | Regular, Medium, SemiBold, Bold |
| Montserrat | Regular, Medium, SemiBold, Bold |
| Nunito | Regular, Medium, SemiBold, Bold |
| Lato | Regular, Bold |

Font file names are lowercase and follow the pattern
`<family>_<weight>.ttf` (for example `inter_semibold.ttf`). Only files
actually present in `res/font` are compiled into the APK. A family
with no files present is hidden from the font picker; a selected
family that is absent falls back safely to the system font while the
choice stays saved, and a missing weight uses the nearest available
one. Changing the font does not change text sizes, line heights or
spacing, and Android supplies fallback glyphs for characters a bundled
font does not contain.

## Licensing

The bundled fonts are distributed under the SIL Open Font License
1.1; the full license text is in `licenses/OFL-1.1.txt` and the
per-family copyright notices are collected in
`THIRD_PARTY_NOTICES.md` ("Fonts"). Attribution: Vazirmatn, Sahel,
Samim, Shabnam (Reserved Font Name "Shabnam") and Gandom by Saber
Rastikerdar (upstream Sahel releases also retain an Apache License
2.0 notice for any non-Arabic glyphs/data borrowed from Open Sans);
Inter by Rasmus Andersson (The Inter Project Authors); Poppins by
Indian Type Foundry and Jonny Pinhorn (The Poppins Project Authors);
Montserrat by Julieta Ulanovsky and collaborators (The
Montserrat.Git Project Authors); Nunito by Vernon Adams and
collaborators (The Nunito Project Authors); and Lato by Łukasz
Dziedzic (tyPoland). When adding or replacing a font, use a genuine,
correctly licensed file, record its upstream version, and keep its
original copyright notice with it. Do not rename another font to one
of these file names or add dummy resources.
