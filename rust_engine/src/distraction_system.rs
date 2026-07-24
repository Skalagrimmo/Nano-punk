// rust_engine/src/distraction_system.rs
// Implements throwing sound distraction devices (Outlast-style rock/flare toss).
// Distraction projectiles divert drone patrols dynamically to create safe passages.

use bevy::prelude::*;
use crate::{SecurityDrone, EnemyPathfinder, DroneBehaviorState, Point};
use crate::astar_path; // Use pathfinding from the main engine library

#[derive(Component, Debug, Reflect)]
#[reflect(Component)]
pub struct DistractionProjectile {
    pub velocity: Vec3,
    pub lifetime: f32,
}

#[derive(Component, Debug, Reflect)]
#[reflect(Component)]
pub struct SoundLure {
    pub radius: f32,
    pub intensity: f32,
    pub duration: f32,
}

/// System to handle spawning distractions when 'F' key is pressed.
/// Projects the distraction in the direction the player is looking, creating a physical vector dot.
pub fn player_throw_distraction_system(
    mut commands: Commands,
    keyboard_input: Res<ButtonInput<KeyCode>>,
    player_query: Query<&Transform, With<crate::Player>>,
) {
    if keyboard_input.just_pressed(KeyCode::KeyF) {
        let player_transform = match player_query.get_single() {
            Ok(t) => t,
            Err(_) => return,
        };

        let forward = player_transform.forward();
        let spawn_pos = player_transform.translation + forward * 0.8;

        info!("Distraction device thrown!");

        // Spawn vector wireframe representing the small spinning decoy beacon
        commands.spawn((
            DistractionProjectile {
                velocity: forward * 6.0 + Vec3::new(0.0, 3.5, 0.0), // Pitch upward slightly
                lifetime: 2.5,
            },
            Transform::from_translation(spawn_pos),
            crate::VectorWireframe {
                vertices: vec![
                    Vec3::new(-0.15, 0.0, 0.0),
                    Vec3::new(0.15, 0.0, 0.0),
                    Vec3::new(0.0, -0.15, 0.0),
                    Vec3::new(0.0, 0.15, 0.0),
                ],
                indices: vec![0, 1, 2, 3],
                color_rgba: [0.0, 0.9, 1.0, 1.0], // Glowing cyan flare
                is_dirty: true,
            }
        ));
    }
}

/// System that updates flying decoy coordinates and triggers sound waves upon floor impact.
pub fn distraction_physics_system(
    time: Res<Time>,
    mut commands: Commands,
    mut projectile_query: Query<(Entity, &mut Transform, &mut DistractionProjectile)>,
) {
    for (entity, mut transform, mut projectile) in projectile_query.iter_mut() {
        // Simple kinematic integration
        let dt = time.delta_seconds();
        projectile.lifetime -= dt;

        // Apply gravity vector
        projectile.velocity.y -= 9.81 * dt;
        transform.translation += projectile.velocity * dt;

        // Check if hit floor plane (y = 0.25 on our layout)
        if transform.translation.y <= 0.25 || projectile.lifetime <= 0.0 {
            transform.translation.y = 0.25;
            let impact_pos = transform.translation;

            info!("Distraction impact! High-pitch electronic sound lure deployed.");

            // Despawn projectile entity
            commands.entity(entity).despawn_recursive();

            // Spawn sound lure wave ripples
            commands.spawn((
                SoundLure {
                    radius: 12.0, // Alert radius
                    intensity: 1.0,
                    duration: 4.0, // Active for 4 seconds
                },
                Transform::from_translation(impact_pos),
                crate::VectorWireframe {
                    vertices: vec![
                        Vec3::new(-0.8, 0.0, -0.8),
                        Vec3::new(0.8, 0.0, -0.8),
                        Vec3::new(0.8, 0.0, 0.8),
                        Vec3::new(-0.8, 0.0, 0.8),
                    ],
                    indices: vec![0, 1, 1, 2, 2, 3, 3, 0],
                    color_rgba: [1.0, 0.5, 0.0, 0.8], // Warning ripple indicator
                    is_dirty: true,
                }
            ));
        }
    }
}

/// System to handle Drones being attracted to SoundLures.
/// Drones within the radius of an active SoundLure will pause their routine patrols,
/// recalculate A* paths to the sound source, and move to investigate (Lure state).
pub fn drone_lure_alert_system(
    time: Res<Time>,
    world: Res<crate::ProceduralWorld>,
    mut lure_query: Query<(Entity, &Transform, &mut SoundLure, &mut crate::VectorWireframe)>,
    mut drone_query: Query<(&Transform, &mut SecurityDrone, &mut EnemyPathfinder)>,
    mut commands: Commands,
) {
    for (lure_entity, lure_transform, mut lure, mut wireframe) in lure_query.iter_mut() {
        lure.duration -= time.delta_seconds();

        // Pulsate visual sound rings
        let scale = 1.0 + (lure.duration * 3.5).sin() * 0.2;
        for vertex in wireframe.vertices.iter_mut() {
            *vertex *= scale;
        }
        wireframe.is_dirty = true;

        if lure.duration <= 0.0 {
            commands.entity(lure_entity).despawn_recursive();
            continue;
        }

        // Lure close drones
        for (drone_transform, mut drone, mut pathfinder) in drone_query.iter_mut() {
            let dist = drone_transform.translation.distance(lure_transform.translation);

            if dist <= lure.radius && drone.current_state != DroneBehaviorState::Alert {
                // Divert patrol path to focus coordinates
                let start_p = Point {
                    x: drone_transform.translation.x.round() as i32,
                    y: drone_transform.translation.z.round() as i32,
                };
                let lure_p = Point {
                    x: lure_transform.translation.x.round() as i32,
                    y: lure_transform.translation.z.round() as i32,
                };

                if let Some(path) = astar_path(start_p, lure_p, &world.heightmap) {
                    pathfinder.path = crate::smooth_path(&path, 3);
                    pathfinder.current_index = 0;
                    drone.current_state = DroneBehaviorState::Pursuit; // Force state shift to investigate
                    info!("Security Drone #{} diverted by sound lure.", drone.identification_id);
                }
            }
        }
    }
}
