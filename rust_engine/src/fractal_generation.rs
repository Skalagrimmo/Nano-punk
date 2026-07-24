// rust_engine/src/fractal_generation.rs
// System for procedural fractal mutations (Mandelbulb, Julia, Menger Sponge integration).
// Drives the dynamic shifts in our 3D Distance Impostor fields to simulate insanity.

use bevy::prelude::*;
use crate::voxel_rendering::FractalParams;
use crate::Player;

// --- Components ---

#[derive(Component, Debug, Reflect)]
#[reflect(Component)]
pub struct FractalAnomaly {
    pub base_seed: Vec4,
    pub active_mutation_rate: f32,
    pub energy_charge: f32,
    pub pulsation_speed: f32,
}

impl Default for FractalAnomaly {
    fn default() -> Self {
        FractalAnomaly {
            base_seed: Vec4::new(-0.4, 0.6, 0.1, 0.05),
            active_mutation_rate: 0.25,
            energy_charge: 1.0,
            pulsation_speed: 1.2,
        }
    }
}

// --- Systems ---

/// The FractalMutator system animates parameters in FractalParams resource
/// Shifting the Julia seeds and Mandelbulb powers over time using trigonometric oscillations.
/// When the player gets closer to an active FractalAnomaly, the mutation rate increases,
/// simulating a warping, unstable environment (insanity radiation spike).
pub fn fractal_mutator_system(
    time: Res<Time>,
    player_query: Query<(&Transform, &Player)>,
    anomaly_query: Query<(&Transform, &FractalAnomaly)>,
    mut fractal_params: ResMut<FractalParams>,
) {
    let delta = time.delta_seconds();
    let elapsed = time.elapsed_seconds();

    // 1. Core structural oscillations (Mandelbulb power breathes slightly)
    fractal_params.power = 8.0 + (elapsed * 0.45).sin() * 0.5;

    // Check player state to modify visual parameters
    if let Ok((player_transform, player)) = player_query.get_single() {
        let p_pos = player_transform.translation;
        
        let mut min_distance = f32::MAX;
        let mut nearest_anomaly_mutation_rate = 0.15;

        for (anom_transform, anomaly) in anomaly_query.iter() {
            let dist = p_pos.distance(anom_transform.translation);
            if dist < min_distance {
                min_distance = dist;
                nearest_anomaly_mutation_rate = anomaly.active_mutation_rate;
            }
        }

        // 2. Adaptive mutation speed: faster shifts when closer to anomalies or when willpower integrity is failing
        let integrity_factor = (100.0 - player.willpower_integrity) / 100.0; // 0.0 (healthy) to 1.0 (insane)
        let proximity_factor = if min_distance < 15.0 {
            (15.0 - min_distance) / 15.0 // 0.0 (far) to 1.0 (on top of it)
        } else {
            0.0
        };

        let combined_warp = (integrity_factor * 0.6 + proximity_factor * 0.4).clamp(0.0, 1.0);
        let dynamic_mutation_rate = nearest_anomaly_mutation_rate + combined_warp * 0.85;

        fractal_params.mutation_rate = dynamic_mutation_rate;
        fractal_params.insanity_radius = 4.0 + combined_warp * 10.0;

        // Higher iterations near intense focal zones to capture precise edge boundaries, lowering elsewhere for optimization
        fractal_params.iterations = if combined_warp > 0.7 {
            20 // High visual fidelity up close
        } else if combined_warp < 0.2 {
            10 // Render budget optimization
        } else {
            15
        };

        // 3. Shift the Julia Seed Vector dynamically to morph the 3D distance field boundaries
        let mut seed = fractal_params.julia_seed;
        let speed_offset = elapsed * dynamic_mutation_rate;
        
        // Morph the complex coordinates using parametric Lissajous curves
        seed.x = -0.4 + (speed_offset * 1.1).sin() * 0.25;
        seed.y = 0.6 + (speed_offset * 0.8).cos() * 0.2;
        seed.z = 0.1 + (speed_offset * 1.5).sin() * (0.1 + combined_warp * 0.3);
        seed.w = 0.05 * (speed_offset * 0.5).cos();

        fractal_params.julia_seed = seed;
    } else {
        // Fallback smooth oscillation when no player exists
        let mut seed = fractal_params.julia_seed;
        seed.x = -0.4 + (elapsed * 0.15).sin() * 0.1;
        seed.y = 0.6 + (elapsed * 0.12).cos() * 0.08;
        fractal_params.julia_seed = seed;
    }
}
