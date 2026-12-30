type CameraRequests = {
  fitRequest: number;
  lastFitRequest: number | null;
  hasFocusRequest: boolean;
  isReady: boolean;
};

/** Keep requests pending while loading; a complete-route fit also reveals its selected point. */
export function getRouteCameraAction(requests: CameraRequests): 'fit' | 'focus' | null {
  if (!requests.isReady) return null;
  // A new map has no applied request. Resizing the same map never resets this token.
  if (
    requests.lastFitRequest == null ||
    (requests.fitRequest !== 0 && requests.fitRequest !== requests.lastFitRequest)
  ) {
    return 'fit';
  }
  return requests.hasFocusRequest ? 'focus' : null;
}
