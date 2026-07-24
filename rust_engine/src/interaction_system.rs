// rust_engine/src/interaction_system.rs
// Implements the Outlast-style stealth interaction systems.
// Processes activations, terminal hacking, vent hiding, and security lockouts.

use bevy::prelude::*;
use crate::Player;

#[derive(Debug, Clone, Copy, PartialEq, Eq, Hash, Reflect)]
pub enum InteractionType {
    ActivateGenerator, // Reduces insanity (radiation)
    HackTerminal,      // Progresses mission
    EnterVent,         // Hides from drones and restores stealth
    CloseDoor,         // Blocks drone pathfinding
}

#[derive(Component, Debug, Reflect)]
#[reflect(Component)]
pub struct Interactable {
    pub interaction_type: InteractionType,
    pub is_active: bool,
    pub activation_time: f32, // Time needed to hold E / press to complete
    pub range: f32,           // Max distance in meters (usually 2.0)
    pub progress: f32,        // 0.0 to 1.0 progress bar
    pub label: String,        // Label e.g. "ACTIVATE GENERATOR"
    pub unicode_icon: char,   // e.g. '⚡' or '💻'
}

impl Default for Interactable {
    fn default() -> Self {
        Interactable {
            interaction_type: InteractionType::HackTerminal,
            is_active: true,
            activation_time: 2.0,
            range: 2.0,
            progress: 0.0,
            label: "HACK TERMINAL".to_string(),
            unicode_icon: '💻',
        }
    }
}

#[derive(Component, Debug, Default, Reflect)]
#[reflect(Component)]
pub struct Vent {
    pub is_occupied: bool,
    pub ambient_willpower_recovery: f32,
}

#[derive(Component, Debug, Default, Reflect)]
#[reflect(Component)]
pub struct SecurityDoor {
    pub is_closed: bool,
    pub structural_integrity: f32,
}

#[derive(Event)]
pub struct InteractionCompletedEvent {
    pub entity: Entity,
    pub interaction_type: InteractionType,
}

/// System that processes player inputs (press 'E' or touch trigger) and checks proximity to Interactables.
/// Automatically increments action timers, hides player inside vents, or executes generator restarts.
pub fn player_interaction_system(
    time: Res<Time>,
    keyboard_input: Res<ButtonInput<KeyCode>>,
    mut player_query: Query<(Entity, &mut Transform, &mut Player)>,
    mut interactables_query: Query<(Entity, &Transform, &mut Interactable, Option<&mut Vent>, Option<&mut SecurityDoor>), Without<Player>>,
    mut event_writer: EventWriter<InteractionCompletedEvent>,
) {
    let (player_entity, mut player_transform, mut player) = match player_query.get_single_mut() {
        Ok(res) => res,
        Err(_) => return,
    };

    // 'E' Key or touch tap (mapped from platform input)
    let is_interacting = keyboard_input.pressed(KeyCode::KeyE);

    let mut inside_vent = false;

    for (entity, target_transform, mut interactable, mut opt_vent, mut opt_door) in interactables_query.iter_mut() {
        if !interactable.is_active {
            continue;
        }

        let distance = player_transform.translation.distance(target_transform.translation);

        if distance <= interactable.range {
            if is_interacting {
                // Increment progress bar
                interactable.progress += time.delta_seconds() / interactable.activation_time;

                if interactable.progress >= 1.0 {
                    // Interaction Complete! Reset state and fire callback
                    interactable.progress = 0.0;
                    
                    match interactable.interaction_type {
                        InteractionType::ActivateGenerator => {
                            // High voltage reboot clears radiation
                            player.willpower_integrity = (player.willpower_integrity + 30.0).clamp(0.0, 100.0);
                            interactable.unicode_icon = '⚡';
                            interactable.label = "GENERATOR RECHARGED".to_string();
                            interactable.is_active = false;
                            info!("Generator online. Local radiation levels lowering.");
                        }
                        InteractionType::HackTerminal => {
                            interactable.unicode_icon = '🔓';
                            interactable.label = "TERMINAL UNLOCKED".to_string();
                            interactable.is_active = false;
                            info!("Terminal override successful. Safety grid disabled.");
                        }
                        InteractionType::EnterVent => {
                            if let Some(mut vent) = opt_vent {
                                vent.is_occupied = !vent.is_occupied;
                                if vent.is_occupied {
                                    interactable.label = "EXIT VENTILATION SHIELD".to_string();
                                    // Move player coordinates deep inside hiding box
                                    player_transform.translation = target_transform.translation;
                                    player.detected_alpha_waves = 0.0; // Drone stealth achieved
                                    inside_vent = true;
                                    info!("Hiding inside ventilation duct.");
                                } else {
                                    interactable.label = "ENTER VENTILATION SHIELD".to_string();
                                    // Move player out of vent slightly
                                    player_transform.translation += Vec3::new(0.0, 0.0, 1.2);
                                    info!("Exiting ventilation systems.");
                                }
                            }
                        }
                        InteractionType::CloseDoor => {
                            if let Some(mut door) = opt_door {
                                door.is_closed = !door.is_closed;
                                if door.is_closed {
                                    interactable.label = "OPEN SECURITY DOOR".to_string();
                                    interactable.unicode_icon = '⛔';
                                    info!("Security blockages sealed.");
                                } else {
                                    interactable.label = "CLOSE SECURITY DOOR".to_string();
                                    interactable.unicode_icon = '🚪';
                                    info!("Security blockages opened.");
                                }
                            }
                        }
                    }

                    event_writer.send(InteractionCompletedEvent {
                        entity,
                        interaction_type: interactable.interaction_type,
                    });
                }
            } else {
                // Decay progress when not actively holding interaction key
                interactable.progress = (interactable.progress - time.delta_seconds() * 0.8).clamp(0.0, 1.0);
            }
        } else {
            interactable.progress = 0.0;
        }
    }

    // Passive vent healing and stealth masking
    if inside_vent {
        player.willpower_integrity = (player.willpower_integrity + time.delta_seconds() * 4.0).clamp(0.0, 100.0);
    }
}
