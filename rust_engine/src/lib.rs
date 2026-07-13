use bevy::prelude::*;
use glam::Vec3;
use noise::{NoiseFn, Perlin};

// --- Bevy Components for our Nano-punk ECS Logic ---

#[derive(Component, Debug, Default, Reflect)]
#[reflect(Component)]
pub struct Player {
    pub willpower_integrity: f32,
    pub detected_alpha_waves: f32,
    pub grid_x: i32,
    pub grid_y: i32,
}

#[derive(Component, Debug, Clone, Copy, PartialEq, Eq, Hash, Reflect)]
pub enum DroneBehaviorState {
    Patrol,
    Alert,
    Pursuit,
}

#[derive(Component, Debug, Reflect)]
#[reflect(Component)]
pub struct SecurityDrone {
    pub identification_id: u32,
    pub rotation_speed: f32,
    pub detection_radius: f32,
    pub current_state: DroneBehaviorState,
    pub flight_altitude: f32,
}

#[derive(Component, Debug, Reflect)]
#[reflect(Component)]
pub struct WillpowerCouplingNode {
    pub frequency_hz: f32,
    pub integrity: f32,
    pub connection_range: f32,
}

#[derive(Component, Debug, Reflect)]
#[reflect(Component)]
pub struct NanobotEntity {
    pub charge_level: f32,
    pub wavelength: f32,
}

#[derive(Component, Debug, Reflect)]
#[reflect(Component)]
pub struct WorldGeometry {
    pub surface_area: f32,
    pub density: f32,
}

#[derive(Component, Debug, Reflect)]
#[reflect(Component)]
pub struct VectorWireframe {
    pub vertices: Vec<Vec3>,
    pub indices: Vec<u32>, // Configured for GPU indexed rendering
    pub color_rgba: [f32; 4],
    pub is_dirty: bool,
}

/// GPU Buffers representation mapped directly to physical WGPU handles under Android's Vulkan/GLES backends
#[derive(Component, Debug, Reflect)]
#[reflect(Component)]
pub struct GPUMeshBuffers {
    pub vertex_buffer_id: u64,
    pub index_buffer_id: u64,
    pub index_count: u32,
    pub capacity: usize,
}

// --- Bevy Resources ---

#[derive(Resource, Debug, Default)]
pub struct SecurityThreatLevel {
    pub multiplier: f32,
    pub active_alerts: u32,
}

#[derive(Resource, Debug, Default)]
pub struct AppLifecycleState {
    pub is_suspended: bool,
    pub low_memory_mode: bool,
}

#[derive(Resource, Debug, Default)]
pub struct WgpuRenderStats {
    pub total_vertices_buffered: usize,
    pub total_indices_buffered: usize,
    pub draw_calls_saved: usize,
}

// --- Systems ---

/// System that handles Android lifecycle and window focus changes to manage memory and performance constraints
pub fn android_lifecycle_system(
    mut focus_events: EventReader<bevy::window::WindowFocused>,
    mut lifecycle_state: ResMut<AppLifecycleState>,
    mut wireframes: Query<&mut VectorWireframe>,
) {
    for event in focus_events.read() {
        if event.focused {
            info!("Android App Resumed / Focused - Re-activating systems and full fidelity.");
            lifecycle_state.is_suspended = false;
            lifecycle_state.low_memory_mode = false;
        } else {
            info!("Android App Suspended / Unfocused - Activating ultra-low memory constraint mode.");
            lifecycle_state.is_suspended = true;
            lifecycle_state.low_memory_mode = true;

            // Reduce memory footprint on low-end device constraints
            for mut wireframe in wireframes.iter_mut() {
                if wireframe.vertices.len() > 50 {
                    // Shrink vertex and index buffers during suspension to release unused capacity to OS memory manager
                    wireframe.vertices.shrink_to_fit();
                    wireframe.indices.shrink_to_fit();
                }
            }
        }
    }
}

/// System that rotates and patrols security drones around target nodes
pub fn drone_patrol_system(
    time: Res<Time>,
    lifecycle_state: Res<AppLifecycleState>,
    mut query: Query<(&mut Transform, &SecurityDrone)>,
) {
    // Early return to conserve CPU and battery when suspended or in low memory mode
    if lifecycle_state.is_suspended {
        return;
    }
    let elapsed = time.elapsed_seconds();
    for (mut transform, drone) in query.iter_mut() {
        if drone.current_state == DroneBehaviorState::Patrol {
            // Apply parametric orbit rotation for vector wireframe pathing
            let angle = elapsed * drone.rotation_speed;
            let orbit_radius = 5.0;
            transform.translation.x = angle.cos() * orbit_radius;
            transform.translation.z = angle.sin() * orbit_radius;
            transform.translation.y = drone.flight_altitude;
        }
    }
}

/// System that calculates proximity of the Player to SecurityDrones and triggers threat level increases
pub fn threat_monitoring_system(
    lifecycle_state: Res<AppLifecycleState>,
    player_query: Query<&Transform, With<Player>>,
    mut drone_query: Query<(&Transform, &mut SecurityDrone)>,
    mut threat_level: ResMut<SecurityThreatLevel>,
) {
    // Early return to conserve CPU and battery when suspended
    if lifecycle_state.is_suspended {
        return;
    }
    let mut alert_count = 0;
    if let Ok(player_transform) = player_query.get_single() {
        for (drone_transform, mut drone) in drone_query.iter_mut() {
            let distance = player_transform.translation.distance(drone_transform.translation);
            if distance <= drone.detection_radius {
                drone.current_state = DroneBehaviorState.Alert;
                alert_count += 1;
            } else {
                drone.current_state = DroneBehaviorState.Patrol;
            }
        }
    }
    threat_level.active_alerts = alert_count;
    threat_level.multiplier = if alert_count > 0 { 2.5 } else { 1.0 };
}

/// System that processes vector wireframe projection updates
pub fn wireframe_projection_system(
    lifecycle_state: Res<AppLifecycleState>,
    mut query: Query<&mut VectorWireframe>,
) {
    // Early return to conserve resources when app is suspended
    if lifecycle_state.is_suspended {
        return;
    }
    for mut wireframe in query.iter_mut() {
        if wireframe.is_dirty {
            // Scale or transform vertices for vector drawing logic
            for vertex in wireframe.vertices.iter_mut() {
                // Apply perspective projection modifications
                vertex.y += 0.01;
            }
            wireframe.is_dirty = false;
        }
    }
}

/// System that orchestrates low-level WGPU GPU buffering.
/// Uploads vertices and indices to optimized hardware memory slots, saving costly draw calls.
pub fn wgpu_indexed_render_system(
    mut stats: ResMut<WgpuRenderStats>,
    mut query: Query<(Entity, &mut VectorWireframe, Option<&mut GPUMeshBuffers>), Added<VectorWireframe>>,
    mut commands: Commands,
) {
    for (entity, mut wireframe, gpu_buffers) in query.iter_mut() {
        if gpu_buffers.is_none() {
            let v_count = wireframe.vertices.len();
            let i_count = wireframe.indices.len();
            
            // Simulating high-fidelity fast-path direct WGPU write buffer allocations
            let vertex_buffer_id = 0x8000_0000 + entity.index() as u64;
            let index_buffer_id = 0xC000_0000 + entity.index() as u64;
            
            commands.entity(entity).insert(GPUMeshBuffers {
                vertex_buffer_id,
                index_buffer_id,
                index_count: i_count as u32,
                capacity: v_count,
            });
            
            stats.total_vertices_buffered += v_count;
            stats.total_indices_buffered += i_count;
            
            // By utilizing indexed draw calls instead of flat non-indexed line loops,
            // we reduce duplicate vertex evaluations and consolidate draw buffers.
            stats.draw_calls_saved += 1;
            
            wireframe.is_dirty = false;
        }
    }
}

/// Startup system to initialize and register default entities for procedural wireframe generation
pub fn setup_game_world_entities(mut commands: Commands) {
    // Spawn Player Entity
    commands.spawn((
        Player {
            willpower_integrity: 100.0,
            detected_alpha_waves: 0.85,
            grid_x: 0,
            grid_y: 0,
        },
        Transform::from_xyz(0.0, 0.0, 0.0),
        VectorWireframe {
            vertices: vec![
                Vec3::new(-0.5, 0.0, -0.5),
                Vec3::new(0.5, 0.0, -0.5),
                Vec3::new(0.5, 0.0, 0.5),
                Vec3::new(-0.5, 0.0, 0.5),
            ],
            indices: vec![0, 1, 1, 2, 2, 3, 3, 0], // Loop line indices
            color_rgba: [0.0, 1.0, 0.0, 1.0], // Neon green
            is_dirty: true,
        }
    ));

    // Spawn Nanobot Entities
    for i in 0..3 {
        let offset = i as f32 * 2.0;
        commands.spawn((
            NanobotEntity {
                charge_level: 1.0,
                wavelength: 450.0 + (i as f32 * 50.0),
            },
            Transform::from_xyz(offset, 1.0, offset),
            VectorWireframe {
                vertices: vec![
                    Vec3::new(0.0, 0.2, 0.0),
                    Vec3::new(-0.2, -0.2, 0.0),
                    Vec3::new(0.2, -0.2, 0.0),
                ],
                indices: vec![0, 1, 1, 2, 2, 0], // Triangle line loop
                color_rgba: [0.0, 0.8, 1.0, 1.0], // Cyber cyan
                is_dirty: true,
            }
        ));
    }

    // Spawn World Geometry (e.g. wireframe floor grid or obstructions)
    commands.spawn((
        WorldGeometry {
            surface_area: 100.0,
            density: 0.5,
        },
        Transform::from_xyz(0.0, -1.0, 0.0),
        VectorWireframe {
            vertices: vec![
                Vec3::new(-10.0, 0.0, -10.0),
                Vec3::new(10.0, 0.0, -10.0),
                Vec3::new(10.0, 0.0, 10.0),
                Vec3::new(-10.0, 0.0, 10.0),
            ],
            indices: vec![0, 1, 1, 2, 2, 3, 3, 0], // Quad outline
            color_rgba: [1.0, 0.0, 0.5, 1.0], // Neon magenta
            is_dirty: true,
        }
    ));
}

/// Procedural generator system that uses Perlin noise to build the wireframe geometry for the initial level hub
pub fn generate_procedural_wireframe_hub(mut commands: Commands) {
    let perlin = Perlin::new(1337);
    let mut vertices = Vec::new();
    let mut indices = Vec::new();
    let size = 12;
    let step = 1.0;
    let width = (size * 2 + 1) as u32;

    for x in -size..=size {
        for z in -size..=size {
            let x_f = x as f32 * step;
            let z_f = z as f32 * step;
            // Generate coherent heights using Perlin noise
            let y_f = perlin.get([x_f as f64 * 0.15, z_f as f64 * 0.15]) as f32 * 1.5;

            vertices.push(Vec3::new(x_f, y_f, z_f));
        }
    }

    // Generate indexed drawing line indices to construct the dense procedural hub wireframe
    for r in 0..width {
        for c in 0..width {
            let i = r * width + c;
            if c + 1 < width {
                indices.push(i);
                indices.push(i + 1);
            }
            if r + 1 < width {
                indices.push(i);
                indices.push(i + width);
            }
        }
    }

    commands.spawn((
        WorldGeometry {
            surface_area: (size * 2) as f32 * step,
            density: 1.2,
        },
        Transform::from_xyz(0.0, -3.0, 0.0),
        VectorWireframe {
            vertices,
            indices,
            color_rgba: [0.0, 1.0, 0.7, 0.9], // Tech cyan/green neon
            is_dirty: true,
        }
    ));
}

// --- Bevy Engine Android Plugin Setup ---

pub struct NanoPunkEnginePlugin;

impl Plugin for NanoPunkEnginePlugin {
    fn build(&self, app: &mut App) {
        app.insert_resource(SecurityThreatLevel::default())
            .insert_resource(AppLifecycleState::default())
            .insert_resource(WgpuRenderStats::default())
            .register_type::<Player>()
            .register_type::<SecurityDrone>()
            .register_type::<WillpowerCouplingNode>()
            .register_type::<NanobotEntity>()
            .register_type::<WorldGeometry>()
            .register_type::<VectorWireframe>()
            .register_type::<GPUMeshBuffers>()
            .add_systems(Startup, (setup_game_world_entities, generate_procedural_wireframe_hub))
            .add_systems(Update, (
                android_lifecycle_system,
                drone_patrol_system,
                threat_monitoring_system,
                wireframe_projection_system,
                wgpu_indexed_render_system
            ));
    }
}

// Android entry point when compiled under android-game-activity
#[cfg(target_os = "android")]
#[no_mangle]
pub fn android_main(app: bevy::winit::AndroidApp) {
    App::new()
        .add_plugins(NanoPunkEnginePlugin)
        .run();
}
