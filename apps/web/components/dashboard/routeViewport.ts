export type ViewportRect = { left: number; top: number; right: number; bottom: number };
type Point = { latitude: number; longitude: number };

/** Both maps occupy their own grid cell; only controls drawn over that cell need padding. */
export function getMapPadding(container: HTMLElement) {
  const mapLayer = container.closest('.cartographer-map-layer') ?? container;
  const obstacles = Array.from(
    mapLayer.querySelectorAll<HTMLElement>(
      '.map-control-stack, .route-map-add-notice, .route-assistant-map-legend, .maplibregl-ctrl-scale, .maplibregl-ctrl-attrib',
    ),
  )
    .filter((element) => window.getComputedStyle(element).visibility !== 'hidden')
    .map((element) => element.getBoundingClientRect());
  return getRouteViewportPadding(container.getBoundingClientRect(), obstacles);
}

/** Reserve only space that overlaps the map. Desktop panels normally sit outside it. */
export function getRouteViewportPadding(viewport: ViewportRect, obstacles: ViewportRect[]) {
  const width = Math.max(1, viewport.right - viewport.left);
  const height = Math.max(1, viewport.bottom - viewport.top);
  const gap = Math.min(48, width / 5, height / 5);
  const padding = { top: gap, bottom: gap, left: gap, right: gap };
  for (const obstacle of obstacles) {
    const left = Math.max(viewport.left, obstacle.left);
    const right = Math.min(viewport.right, obstacle.right);
    const top = Math.max(viewport.top, obstacle.top);
    const bottom = Math.min(viewport.bottom, obstacle.bottom);
    if (right <= left || bottom <= top) continue;
    // Use the smallest inset that clears the control, including a vertical zoom stack.
    const insets = {
      top: bottom - viewport.top,
      bottom: viewport.bottom - top,
      left: right - viewport.left,
      right: viewport.right - left,
    };
    const edges = ['top', 'bottom', 'left', 'right'] as const;
    const edge = edges.reduce((a, b) => (insets[b] < insets[a] ? b : a));
    padding[edge] = Math.max(padding[edge], insets[edge] + gap);
  }
  // Keep a positive camera viewport even in small map previews.
  const horizontalScale = Math.min(1, (width - 1) / (padding.left + padding.right));
  const verticalScale = Math.min(1, (height - 1) / (padding.top + padding.bottom));
  padding.left *= horizontalScale;
  padding.right *= horizontalScale;
  padding.top *= verticalScale;
  padding.bottom *= verticalScale;
  return padding;
}

/** Unwrap only at the renderer boundary; stored coordinates remain within ±180°. */
export function getRouteCoordinates(points: Point[]): [number, number][] {
  let longitude = points[0]?.longitude ?? 0;
  return points.map((point) => {
    longitude = point.longitude + 360 * Math.round((longitude - point.longitude) / 360);
    return [longitude, point.latitude];
  });
}

export function getRouteBounds(points: Point[]): [[number, number], [number, number]] | null {
  if (points.length === 0) return null;
  const coordinates = getRouteCoordinates(points);
  let west = coordinates[0][0];
  let east = west;
  let south = coordinates[0][1];
  let north = south;
  for (const [longitude, latitude] of coordinates) {
    west = Math.min(west, longitude);
    east = Math.max(east, longitude);
    south = Math.min(south, latitude);
    north = Math.max(north, latitude);
  }
  return [
    [west, south],
    [east, north],
  ];
}
