// rust_engine/src/faction_behavior.rs
// Implements the behavioral adaptation loops for different factions.
// Adjusts detection footprints, paths, and insanity radiation based on genetics and player stealth.

use bevy::prelude::*;
use crate::{SecurityDrone, EnemyPathfinder, Player, DroneBehaviorState};
use crate::genetic_evolution::{EvolutionaryAgent, FactionType};

#[derive(Component, Debug, Reflect)]
#[reflect(Component)]
pub struct InsanityRadiationField {
    pub base_intensity: f32,
    pub field_radius: f32,
}

/// Adaptive Behavior system for different factions:
/// - Hive Defenders: Aggressive pursue behaviors, fast pathfinding speed.
/// - Scavengers: Keep range from distractions, slow down to sneak up on player quietly.
/// - Fractal Mutants: Radiate passive insanity field that breaks the player's willpower meter up close.
pub fn faction_behavior_adaptation_system(
    time: Res<Time>,
    mut player_query: Query<(&Transform, &mut Player)>,
    mut agents_query: Query<(Entity, &Transform, &mut SecurityDrone, &mut EnemyPathfinder, &mut EvolutionaryAgent, Option<&InsanityRadiationField>)>,
) {
    let (player_transform, mut player) = match player_query.get_single_mut() {
        Ok(res) => res,
        Err(_) => return,
    };

    let p_pos = player_transform.translation;

    for (_entity, transform, mut drone, mut pathfinder, mut evolutionary_agent, opt_rad) in agents_query.iter_mut() {
        let distance = transform.translation.distance(p_pos);

        // Adjust speed based on evolved genome properties
        pathfinder.speed = evolutionary_agent.genome.max_speed;
        drone.detection_radius = evolutionary_agent.genome.detection_radius;

        // Apply faction-specific decision tree logic
        match evolutionary_agent.faction {
            FactionType::HiveDefender => {
                // High aggression: if in Pursuit state, move faster
                if drone.current_state == DroneBehaviorState::Pursuit {
                    pathfinder.speed *= 1.25 * evolutionary_agent.genome.aggression_multiplier;
                    evolutionary_agent.target_acquired_ticks += 1;
                }
            }
            FactionType::Scavenger => {
                // Stealthy / sneaky predator behaviors
                if distance < drone.detection_radius * 1.5 {
                    // Slow down and damp movement noise to sneak up on player's shadow
                    pathfinder.speed *= 0.75;
                }
                
                if drone.current_state == DroneBehaviorState::Alert {
                    // Alert neighbors if within range
                    evolutionary_agent.target_acquired_ticks += 1;
                }
            }
            FactionType::FractalMutant => {
                // Highly chaotic: apply minor random position drift / vibration
                let mut rng = rand::thread_rng();
                let drift = Vec3::new(
                    rng.gen_range(-0.1..0.1),
                    0.0,
                    rng.gen_range(-0.1..0.1)
                );
                // Apply chaotic jitter to flight altitude
                drone.flight_altitude = 1.8 + (time.elapsed_seconds() * 5.0).sin() * 0.25;

                // Passive insanity radiation damage to player's willpower integrity
                if let Some(rad) = opt_rad {
                    if distance <= rad.field_radius {
                        let intensity = rad.base_intensity * (1.0 - distance / rad.field_radius) * time.delta_seconds();
                        player.willpower_integrity = (player.willpower_integrity - intensity * 15.0).clamp(0.0, 100.0);
                        evolutionary_agent.damage_dealt += intensity;
                    }
                }
            }
        }
    }
}
