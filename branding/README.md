# Kestrel branding

`palette.json` defines the default light and dark primary colors for Android and Web.
Each platform tests its own theme against these values. Dynamic colors and icon gradients are independent.

## Icons

`kestrel-icon.json` is the source of truth for Kestrel’s brand mark, colors, canvas, and Web corner radius.

The A6 (流羽) falcon uses a square `artworkSize` coordinate system. Each entry in `layers` draws one filled path in order. Its unique `id` identifies the gradient. The `from` and `to` points define its axis. Supply at least two `colors`; the generator spaces them evenly along the axis.

The Web favicon and brand image use the full canvas. Android centers the artwork in the 66 dp safe zone of a 108 dp adaptive icon. Keep the complete outline in the `silhouette` layer. Themed icons, notifications and tinted toolbar marks use that outline with `monochromeCutouts` removed using the even-odd fill rule.

After changing the manifest, run:

```sh
just icons
just icons-check
```

The generator updates the committed Web favicon and Android adaptive-icon layers. Do not edit generated icon files directly.

UI glyphs remain native to each platform and are centralized separately:

- Web: `apps/web/components/ui/icons.tsx` wraps Radix Icons.
- Android: `apps/android/src/main/java/dev/narumi/kestrel/ui/components/KestrelIcons.kt` wraps Material icons.
