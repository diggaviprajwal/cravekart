import { registerPlugin } from '@capacitor/core';
const BackgroundGeolocation = registerPlugin('BackgroundGeolocation');

/**
 * Starts persistent background GPS tracking for CraveKart Android APK builds
 * so telemetry keeps flowing over /ws/partner even when the screen locks.
 */
export async function startNativeRiderTracking(wsUrl) {
    const ws = new WebSocket(wsUrl);
    const watcherId = await BackgroundGeolocation.addWatcher(
        {
            backgroundMessage: 'CraveKart Rider live delivery GPS active',
            backgroundTitle: 'CraveKart Delivery Mode',
            requestPermissions: true,
            stale: false,
            distanceFilter: 10
        },
        (location, error) => {
            if (error || !location) return;
            if (ws.readyState === WebSocket.OPEN) {
                ws.send(JSON.stringify({
                    type: 'PING',
                    lat: location.latitude,
                    lng: location.longitude,
                    accuracy: location.accuracy,
                    speed: location.speed || 0,
                    heading: location.bearing || 0,
                    ts: location.time || Date.now()
                }));
            }
        }
    );
    return () => BackgroundGeolocation.removeWatcher({ id: watcherId });
}
