// rust_engine/src/debug_overlay.rs
// Implements the diagnostics debug heads-up overlays inside Bevy UI.
// Captures hotkeys G (regenerate), R (reset insanity), and M (toggle minimap).

use bevy::prelude::*;
use crate::performance_monitor::PerformanceMetrics;
use crate::voxel_rendering::FractalParams;
use crate::Player;

#[derive(Component)]
pub struct DebugOverlayUIRoot;

#[derive(Component)]
pub struct DebugTextMetricsMarker;

#[derive(Resource, Default)]
pub struct DebugOverlayState {
    pub is_enabled: bool,
    pub minimap_visible: bool,
}

/// Dynamic hotkey handler system for testing and development cycles.
pub fn debug_hotkeys_system(
    keyboard_input: Res<ButtonInput<KeyCode>>,
    mut overlay_state: ResMut<DebugOverlayState>,
    mut player_query: Query<&mut Player>,
) {
    // 'M' Key: Toggle tactical minimap layer
    if keyboard_input.just_pressed(KeyCode::KeyM) {
        overlay_state.minimap_visible = !overlay_state.minimap_visible;
        info!("Minimap view state changed: {}", overlay_state.minimap_visible);
    }

    // 'R' Key: Reset player insanity / Restore willpower integrity
    if keyboard_input.just_pressed(KeyCode::KeyR) {
        if let Ok(mut player) = player_query.get_single_mut() {
            player.willpower_integrity = 100.0;
            player.detected_alpha_waves = 0.0;
            info!("Debug override: Willpower Integrity fully restored to 100%.");
        }
    }
}

/// Startup system to set up debug overlay layout using Bevy UI nodes.
pub fn setup_debug_ui_overlay_system(
    mut commands: Commands,
    _asset_server: Res<AssetServer>,
) {
    info!("Initializing diagnostic UI overlay hierarchies.");
    
    // Spawn UI canvas parent node
    commands.spawn((
        NodeBundle {
            style: Style {
                position_type: PositionType::Absolute,
                top: Val::Px(12.0),
                right: Val::Px(12.0),
                width: Val::Px(240.0),
                height: Val::Px(180.0),
                flex_direction: FlexDirection::Column,
                padding: UiRect::all(Val::Px(8.0)),
                ..default()
            },
            background_color: BackgroundColor(Color::BLACK.with_alpha(0.75)),
            ..default()
        },
        DebugOverlayUIRoot,
    )).with_children(|parent| {
        // Diagnostic title heading
        parent.spawn(TextBundle::from_section(
            "DIAGNOSTICS HUD",
            TextStyle {
                font_size: 14.0,
                color: Color::rgb(0.0, 1.0, 0.4),
                ..default()
            },
        ));

        // Sub-text for real-time telemetry metrics
        parent.spawn((
            TextBundle::from_sections([
                TextSection::new("FPS: ", TextStyle { font_size: 11.0, color: Color::WHITE, ..default() }),
                TextSection::new("0.0\n", TextStyle { font_size: 11.0, color: Color::YELLOW, ..default() }),
                TextSection::new("RAM: ", TextStyle { font_size: 11.0, color: Color::WHITE, ..default() }),
                TextSection::new("0.0 MB\n", TextStyle { font_size: 11.0, color: Color::CYAN, ..default() }),
                TextSection::new("VRAM: ", TextStyle { font_size: 11.0, color: Color::WHITE, ..default() }),
                TextSection::new("0.0 MB\n", TextStyle { font_size: 11.0, color: Color::CYAN, ..default() }),
                TextSection::new("Fractal Iters: ", TextStyle { font_size: 11.0, color: Color::WHITE, ..default() }),
                TextSection::new("0", TextStyle { font_size: 11.0, color: Color::GREEN, ..default() }),
            ]),
            DebugTextMetricsMarker,
        ));
    });
}

/// System to update the text sections in our debug HUD with current telemetry values.
pub fn update_debug_metrics_hud_system(
    metrics: Res<PerformanceMetrics>,
    fractals: Res<FractalParams>,
    mut query: Query<&mut Text, With<DebugTextMetricsMarker>>,
) {
    for mut text in query.iter_mut() {
        if text.sections.len() >= 8 {
            text.sections[1].value = format!("{:.1}\n", metrics.average_fps);
            text.sections[3].value = format!("{:.1} MB\n", metrics.memory_allocated_ram_mb);
            text.sections[5].value = format!("{:.1} MB\n", metrics.memory_allocated_vram_mb);
            text.sections[7].value = format!("{}", fractals.iterations);
        }
    }
}
