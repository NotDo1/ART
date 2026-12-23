package com.aethelgard.astralblade.client;

public class CameraFxState {
    private static float shakeIntensity = 0.0F;
    private static int ticksLeft = 0;
    private static int maxTicks = 1;
    private static float fovOffset = 0.0F;

    public static void trigger(float intensity, int durationTicks, float fov) {
        shakeIntensity = Math.max(shakeIntensity, intensity);
        ticksLeft = Math.max(ticksLeft, durationTicks);
        maxTicks = Math.max(durationTicks, 1);
        fovOffset = fov;
    }

    public static void tick() {
        if (ticksLeft > 0) {
            ticksLeft--;
            float decay = ticksLeft / (float) maxTicks;
            shakeIntensity *= 0.88F;
            fovOffset *= 0.86F;
            if (decay <= 0.01F) {
                shakeIntensity = 0.0F;
                fovOffset = 0.0F;
            }
        } else {
            shakeIntensity = 0.0F;
            fovOffset = 0.0F;
        }
    }

    public static float getShakeIntensity() {
        return shakeIntensity;
    }

    public static float getFovOffset() {
        return fovOffset;
    }
}
