// rust_engine/src/interact_prompt_system.rs
// Manages the visual proximity prompts, vector highlights, and feedback strings.

use bevy::prelude::*;
use crate::Player;
use crate::interaction_system::Interactable;
use crate::VectorWireframe;

#[derive(Component, Debug, Default)]
pub struct ProximityPromptUI {
    pub display_text: String,
    pub is_visible: bool,
}

/// System to detect if the player is within range of an interactable entity.
/// Highlights the closest interactable with an intense green vector wireframe glow,
/// and updates the HUD prompt text with instructions (e.g., "[E] HACK TERMINAL (50%)").
pub fn interact_prompt_system(
    player_query: Query<&Transform, With<Player>>,
    mut interactables_query: Query<(&Transform, &Interactable, &mut VectorWireframe)>,
    mut prompt_ui: ResMut<ProximityPromptUI>,
) {
    let player_transform = match player_query.get_single() {
        Ok(t) => t,
        Err(_) => return,
    };

    let p_pos = player_transform.translation;
    let mut closest_interactable: Option<(&Interactable, Entity)> = None;
    let mut min_dist = f32::MAX;

    for (_entity, target_transform, interactable, mut wireframe) in interactables_query.iter_mut() {
        let dist = p_pos.distance(target_transform.translation);

        if dist <= interactable.range {
            // Proximity highlight: turn active wireframes into bright glowing matrices
            wireframe.color_rgba = [0.0, 1.0, 0.4, 0.95]; // High-contrast green glow
            wireframe.is_dirty = true;

            if dist < min_dist {
                min_dist = dist;
                closest_interactable = Some((interactable, _entity));
            }
        } else {
            // Restore standard vector colors when out of range
            wireframe.color_rgba = [0.0, 0.6, 0.3, 0.4]; // Dimmable background matrix
            wireframe.is_dirty = true;
        }
    }

    // Update global prompt UI state
    if let Some((interactable, _)) = closest_interactable {
        prompt_ui.is_visible = true;
        
        let progress_pct = (interactable.progress * 100.0).round() as u32;
        if progress_pct > 0 {
            prompt_ui.display_text = format!(
                "HOLD [E] {} {} ({}%)",
                interactable.unicode_icon,
                interactable.label,
                progress_pct
            );
        } else {
            prompt_ui.display_text = format!(
                "TAP [E] {} {}",
                interactable.unicode_icon,
                interactable.label
            );
        }
    } else {
        prompt_ui.is_visible = false;
        prompt_ui.display_text = String::new();
    }
}
