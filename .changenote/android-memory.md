---
kestrel: patch
---

Android releases the map in the background and restores the view when you return. To reduce memory use with large Favorites libraries, Kestrel fetches only the names it needs for the map and player, and reuses a renderer when map thumbnails are on.
