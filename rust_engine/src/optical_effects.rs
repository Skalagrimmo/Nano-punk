// rust_engine/src/optical_effects.rs
// Manages post-processing, light refractions, reflection bounces, and adaptive quality levels.
// Optimized dynamically for Android ARM Mali/Adreno GPUs.

use bevy::prelude::*;

#[derive(Debug, Clone, Copy, PartialEq, Eq, PartialOrd, Ord, Hash, Reflect)]
pub enum QualityLevel {
    Low,
    Medium,
    High,
}

#[derive(Resource, Debug, Clone, Reflect)]
#[reflect(Resource)]
pub struct QualitySettings {
    pub level: QualityLevel,
    pub max_reflection_bounces: u32,
    pub enable_refractions: bool,
    pub index_of_refraction: f32, // e.g., 1.33 for water/glass, 2.42 for diamond
    pub max_raymarch_steps: u32,
    pub resolution_scale: f32,
    pub apply_chromatic_aberration: bool,
    pub apply_scanlines: bool,
}

impl Default for QualitySettings {
    fn default() -> Self {
        QualitySettings {
            level: QualityLevel::Medium,
            max_reflection_bounces: 1,
            enable_refractions: true,
            index_of_refraction: 1.33,
            max_raymarch_steps: 60,
            resolution_scale: 0.85, // Sub-render scale to keep filling rates high on mobile
            apply_chromatic_aberration: true,
            apply_scanlines: true,
        }
    }
}

// System to initialize quality profiles based on NDK target configuration
pub fn configure_initial_hardware_profile_system(
    mut settings: ResMut<QualitySettings>,
) {
    #[cfg(target_os = "android")]
    {
        // Detect mobile hardware limitations (e.g. low-end Snapdragon vs premium chips)
        // Set dynamic overrides
        info!("Detecting Android GPU profile. Initializing adaptive sub-rendering scales.");
        settings.level = QualityLevel::Low; // Safer fallback on Android
        settings.max_reflection_bounces = 0;
        settings.enable_refractions = false;
        settings.max_raymarch_steps = 40;
        settings.resolution_scale = 0.70; // High-performance resolution scaling for stable 60 FPS
        settings.apply_chromatic_aberration = false; // Turn off expensive fragment passes
    }

    #[cfg(not(target_os = "android"))]
    {
        // Desktop / development target defaults to full visual fidelity
        settings.level = QualityLevel::High;
        settings.max_reflection_bounces = 2;
        settings.enable_refractions = true;
        settings.max_raymarch_steps = 100;
        settings.resolution_scale = 1.0;
        settings.apply_chromatic_aberration = true;
    }
}

/// Dynamic Quality Adjustment System based on runtime performance.
/// Monitors framing intervals and steps settings up or down recursively to maintain target frame rates.
pub fn adaptive_performance_throttle_system(
    time: Res<Time>,
    mut settings: ResMut<QualitySettings>,
    mut cooldown: Local<f32>,
) {
    if *cooldown > 0.0 {
        *cooldown -= time.delta_seconds();
        return;
    }

    let fps = 1.0 / time.delta_seconds_f64();

    if fps < 25.0 {
        // High framing lag detected. Drop settings instantly to prevent screen freeze
        match settings.level {
            QualityLevel::High => {
                settings.level = QualityLevel::Medium;
                settings.max_reflection_bounces = 1;
                settings.max_raymarch_steps = 60;
                settings.resolution_scale = 0.8;
                info!("Performance drop! Downscaling to MEDIUM. Target FPS: 30-60");
            }
            QualityLevel::Medium => {
                settings.level = QualityLevel::Low;
                settings.max_reflection_bounces = 0;
                settings.enable_refractions = false;
                settings.max_raymarch_steps = 35;
                settings.resolution_scale = 0.65;
                settings.apply_chromatic_aberration = false;
                info!("Low performance constraint! Emergency scale to LOW. Rendering optimizations active.");
            }
            QualityLevel::Low => {
                // Already at minimum rendering scale
                if settings.resolution_scale > 0.5 {
                    settings.resolution_scale -= 0.05;
                }
            }
        }
        *cooldown = 4.0; // 4 second stability cooling period before scaling again
    } else if fps > 55.0 {
        // High frame-rate headroom detected. We can scale up to enhance visual fidelity
        match settings.level {
            QualityLevel::Low => {
                settings.level = QualityLevel::Medium;
                settings.max_reflection_bounces = 1;
                settings.enable_refractions = true;
                settings.max_raymarch_steps = 60;
                settings.resolution_scale = 0.85;
                settings.apply_chromatic_aberration = true;
                info!("Sufficient hardware overhead detected! Upscaling to MEDIUM quality.");
            }
            QualityLevel::Medium => {
                settings.level = QualityLevel::High;
                settings.max_reflection_bounces = 2;
                settings.enable_refractions = true;
                settings.max_raymarch_steps = 100;
                settings.resolution_scale = 1.0;
                info!("High performance detected! Activating premium HIGH quality details (2x reflection bounces, full resolution).");
            }
            QualityLevel::High => {}
        }
        *cooldown = 8.0; // Wait longer before stepping up further to avoid frame rate judder
    }
}
