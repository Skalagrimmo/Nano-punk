use bevy::prelude::*;
use glam::{Vec3, Vec2};
use noise::{NoiseFn, Perlin};

pub mod voxel_rendering;
pub mod fractal_generation;
pub mod optical_effects;
pub mod interaction_system;
pub mod interact_prompt_system;
pub mod distraction_system;
pub mod genetic_evolution;
pub mod faction_behavior;
pub mod performance_monitor;
pub mod debug_overlay;

// --- Point Struct representing 2D Grid coordinates ---
#[derive(Debug, Clone, Copy, PartialEq, Eq, Hash, Reflect)]
pub struct Point {
    pub x: i32,
    pub y: i32,
}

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

#[derive(Component, Debug, Default, Reflect)]
#[reflect(Component)]
pub struct EnemyPathfinder {
    pub path: Vec<Point>,
    pub current_index: usize,
    pub speed: f32,
    pub target_room_index: usize,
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

#[derive(Component, Debug, Default, Reflect)]
#[reflect(Component)]
pub struct WgpuVectorHud {
    pub scale: f32,
    pub opacity: f32,
    pub is_active: bool,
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

#[derive(Component, Debug, Default, Reflect)]
#[reflect(Component)]
pub struct LevelVoxelTile {
    pub x: i32,
    pub z: i32,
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

#[derive(Resource, Debug, Clone)]
pub struct ProceduralWorld {
    pub width: usize,
    pub height: usize,
    pub heightmap: Vec<Vec<f32>>,
    pub rooms: Vec<Point>,
    pub corridor_paths: Vec<Vec<Point>>,
    pub unicode_map: Vec<Vec<char>>,
}

impl Default for ProceduralWorld {
    fn default() -> Self {
        // Attempt to load from disk cache first
        if let Some(cached) = load_world_from_cache() {
            cached
        } else {
            let width = 32;
            let height = 32;
            let heightmap = generate_heightmap(width, height, 1337);
            let rooms = find_best_room_positions(&heightmap, 5, 8.0);
            let connections = connect_rooms(&rooms, &heightmap);
            let mut corridor_paths = Vec::new();
            let mut all_corridors = Vec::new();

            for &(p1, p2) in &connections {
                if let Some(path) = astar_path(p1, p2, &heightmap) {
                    let smoothed = smooth_path(&path, 4);
                    all_corridors.extend(smoothed.clone());
                    corridor_paths.push(smoothed);
                }
            }

            let unicode_map = generate_unicode_map(&heightmap, &rooms, &all_corridors);
            let world = ProceduralWorld {
                width,
                height,
                heightmap,
                rooms,
                corridor_paths,
                unicode_map,
            };

            // Save to disk cache for future runs
            save_world_to_cache(&world);
            world
        }
    }
}

// --- ALGORITHMS IMPLEMENTATION ---

// 1. PERLIN NOISE (Terrain & Heightmap)
pub fn generate_heightmap(width: usize, height: usize, seed: u32) -> Vec<Vec<f32>> {
    let perlin = Perlin::new(seed);
    let mut heightmap = vec![vec![0.0; height]; width];
    for x in 0..width {
        for y in 0..height {
            // Organic heightmap generation with multiple scales
            let scale1 = 0.08;
            let scale2 = 0.22;
            let nx1 = x as f64 * scale1;
            let ny1 = y as f64 * scale1;
            let nx2 = x as f64 * scale2;
            let ny2 = y as f64 * scale2;

            let val1 = perlin.get([nx1, ny1]) as f32;
            let val2 = perlin.get([nx2, ny2]) as f32 * 0.25;

            let val = (val1 + val2) / 1.25;
            heightmap[x][y] = (val + 1.0) / 2.0; // Scale to [0.0, 1.0]
        }
    }
    heightmap
}

// Helper Node for Binary Heap in A* search
#[derive(Copy, Clone, Eq, PartialEq)]
struct AStarNode {
    point: Point,
    g_score: i32,
    f_score: i32,
}

impl Ord for AStarNode {
    fn cmp(&self, other: &Self) -> std::cmp::Ordering {
        other.f_score.cmp(&self.f_score)
            .then_with(|| self.point.x.cmp(&other.point.x))
            .then_with(|| self.point.y.cmp(&other.point.y))
    }
}

impl PartialOrd for AStarNode {
    fn partial_cmp(&self, other: &Self) -> Option<std::cmp::Ordering> {
        Some(self.cmp(other))
    }
}

// A* Pathfinding helper used to evaluate reachability & connect rooms
pub fn astar_path(
    start: Point,
    end: Point,
    heightmap: &Vec<Vec<f32>>,
) -> Option<Vec<Point>> {
    let width = heightmap.len() as i32;
    let height = heightmap[0].len() as i32;

    let mut open_set = std::collections::BinaryHeap::new();
    let mut g_score = std::collections::HashMap::new();
    let mut came_from = std::collections::HashMap::new();

    g_score.insert(start, 0);
    open_set.push(AStarNode {
        point: start,
        g_score: 0,
        f_score: (start.x - end.x).abs() + (start.y - end.y).abs(),
    });

    while let Some(current_node) = open_set.pop() {
        let current = current_node.point;
        if current == end {
            let mut path = vec![current];
            let mut curr = current;
            while let Some(&prev) = came_from.get(&curr) {
                path.push(prev);
                curr = prev;
            }
            path.reverse();
            return Some(path);
        }

        let current_g = *g_score.get(&current).unwrap_or(&i32::MAX);
        if current_node.g_score > current_g {
            continue;
        }

        let neighbors = [
            Point { x: current.x + 1, y: current.y },
            Point { x: current.x - 1, y: current.y },
            Point { x: current.x, y: current.y + 1 },
            Point { x: current.x, y: current.y - 1 },
        ];

        for neighbor in neighbors {
            if neighbor.x < 0 || neighbor.x >= width || neighbor.y < 0 || neighbor.y >= height {
                continue;
            }

            let h = heightmap[neighbor.x as usize][neighbor.y as usize];
            // Compute cost to penalize water, lava, and reward high ground
            let cost = if h < 0.25 {
                80 // High cost for crossing water
            } else if h > 0.85 {
                50 // High cost for crossing lava
            } else {
                // Lower cost for higher ground to incentivize mountaintop / high-ground paths
                (12.0 * (1.0 - h)) as i32 + 1
            };

            let tentative_g = current_g + cost;
            let neighbor_g = g_score.get(&neighbor).cloned().unwrap_or(i32::MAX);

            if tentative_g < neighbor_g {
                came_from.insert(neighbor, current);
                g_score.insert(neighbor, tentative_g);
                open_set.push(AStarNode {
                    point: neighbor,
                    g_score: tentative_g,
                    f_score: tentative_g + (neighbor.x - end.x).abs() + (neighbor.y - end.y).abs(),
                });
            }
        }
    }

    None
}

// 2. A* ALGORITHM (Room Placement with A* Reachability check)
pub fn find_best_room_positions(
    heightmap: &Vec<Vec<f32>>,
    num_rooms: usize,
    min_distance: f32,
) -> Vec<Point> {
    let width = heightmap.len();
    let height = heightmap[0].len();
    let mut rooms = Vec::new();

    // Center of the map is the starting room seed
    let center = Point {
        x: (width / 2) as i32,
        y: (height / 2) as i32,
    };
    rooms.push(center);

    // Find local maxima and high-ground peaks as candidates
    let mut candidates = Vec::new();
    for x in 1..(width - 1) {
        for y in 1..(height - 1) {
            let h = heightmap[x][y];
            if h > 0.35 && h < 0.8 {
                if h >= heightmap[x-1][y] && h >= heightmap[x+1][y] && h >= heightmap[x][y-1] && h >= heightmap[x][y+1] {
                    candidates.push(Point { x: x as i32, y: y as i32 });
                }
            }
        }
    }

    // Sort candidate spots by height descending (prioritize high ground)
    candidates.sort_by(|&a, &b| {
        let ha = heightmap[a.x as usize][a.y as usize];
        let hb = heightmap[b.x as usize][b.y as usize];
        hb.partial_cmp(&ha).unwrap_or(std::cmp::Ordering::Equal)
    });

    for candidate in candidates {
        if rooms.len() >= num_rooms {
            break;
        }

        // Validate minimum distance constraints
        let mut spaced = true;
        let mut closest_room = rooms[0];
        let mut min_d = f32::MAX;
        for &r in &rooms {
            let dx = (candidate.x - r.x) as f32;
            let dy = (candidate.y - r.y) as f32;
            let dist = (dx * dx + dy * dy).sqrt();
            if dist < min_d {
                min_d = dist;
                closest_room = r;
            }
        }

        if min_d < min_distance {
            spaced = false;
        }

        // Validate that the candidate is reachable using our A* pathfinder
        if spaced {
            if let Some(_path) = astar_path(closest_room, candidate, heightmap) {
                rooms.push(candidate);
            }
        }
    }

    // Secondary fallback in case strict peaks are sparse
    if rooms.len() < num_rooms {
        for x in 0..width {
            for y in 0..height {
                if rooms.len() >= num_rooms {
                    break;
                }
                let pt = Point { x: x as i32, y: y as i32 };
                let mut ok = true;
                for &r in &rooms {
                    let dx = (pt.x - r.x) as f32;
                    let dy = (pt.y - r.y) as f32;
                    let d = (dx * dx + dy * dy).sqrt();
                    if d < min_distance {
                        ok = false;
                        break;
                    }
                }
                if ok && heightmap[x][y] > 0.3 && heightmap[x][y] < 0.8 {
                    rooms.push(pt);
                }
            }
        }
    }

    rooms
}

// 3. DIJKSTRA'S ALGORITHM (Connecting Rooms with short, natural corridors)
pub fn connect_rooms(
    rooms: &Vec<Point>,
    heightmap: &Vec<Vec<f32>>,
) -> Vec<(Point, Point)> {
    let mut connections = Vec::new();
    if rooms.len() < 2 {
        return connections;
    }

    let num_rooms = rooms.len();
    let mut visited = vec![false; num_rooms];
    let mut dist = vec![f32::MAX; num_rooms];
    let mut parent = vec![None; num_rooms];

    dist[0] = 0.0;

    for _ in 0..num_rooms {
        let mut u = None;
        let mut min_val = f32::MAX;
        for i in 0..num_rooms {
            if !visited[i] && dist[i] < min_val {
                min_val = dist[i];
                u = Some(i);
            }
        }

        let u = match u {
            Some(val) => val,
            None => break,
        };

        visited[u] = true;

        if let Some(p) = parent[u] {
            connections.push((rooms[p], rooms[u]));
        }

        for v in 0..num_rooms {
            if !visited[v] {
                let p1 = rooms[u];
                let p2 = rooms[v];
                let dx = (p1.x - p2.x) as f32;
                let dy = (p1.y - p2.y) as f32;
                let step_dist = (dx * dx + dy * dy).sqrt();
                let avg_h = (heightmap[p1.x as usize][p1.y as usize] + heightmap[p2.x as usize][p2.y as usize]) / 2.0;
                let terrain_cost = if avg_h < 0.25 { 30.0 } else if avg_h > 0.85 { 20.0 } else { 0.0 };
                let weight = step_dist + terrain_cost;

                if weight < dist[v] {
                    dist[v] = weight;
                    parent[v] = Some(u);
                }
            }
        }
    }

    // Add 1-2 extra links to allow cyclic paths and prevent a linear tree shape
    if num_rooms >= 4 {
        connections.push((rooms[1], rooms[num_rooms - 1]));
    }

    connections
}

// 4. GAUSS-LEGENDRE / GAUSS-COTES (Path Smoothing using Boole's 5-Point Rule)
pub fn smooth_path(path: &Vec<Point>, iterations: usize) -> Vec<Point> {
    if path.len() < 3 {
        return path.clone();
    }

    let mut coords: Vec<Vec2> = path.iter().map(|p| Vec2::new(p.x as f32, p.y as f32)).collect();
    // 5-point Gauss-Cotes (Boole's Rule) weights: [7/90, 32/90, 12/90, 32/90, 7/90]
    let weights = [7.0 / 90.0, 32.0 / 90.0, 12.0 / 90.0, 32.0 / 90.0, 7.0 / 90.0];

    for _ in 0..iterations {
        let len = coords.len();
        let mut next_coords = coords.clone();

        for i in 1..(len - 1) {
            let mut sum = Vec2::ZERO;
            if i >= 2 && i < len - 2 {
                for k in 0..5 {
                    sum += coords[i - 2 + k] * weights[k];
                }
                next_coords[i] = sum;
            } else {
                // Simpson's 3-point rule fallback near end boundaries
                let simpson = [1.0 / 6.0, 4.0 / 6.0, 1.0 / 6.0];
                for k in 0..3 {
                    sum += coords[i - 1 + k] * simpson[k];
                }
                next_coords[i] = sum;
            }
        }
        coords = next_coords;
    }

    coords.iter().map(|v| Point {
        x: v.x.round() as i32,
        y: v.y.round() as i32,
    }).collect()
}

// 5. UNICODE LAYER GENERATION (Visual Mapping of Level Elements)
pub fn generate_unicode_map(
    heightmap: &Vec<Vec<f32>>,
    rooms: &Vec<Point>,
    corridors: &Vec<Point>,
) -> Vec<Vec<char>> {
    let width = heightmap.len();
    let height = heightmap[0].len();
    let mut map = vec![vec!['▓'; height]; width];

    for x in 0..width {
        for y in 0..height {
            let h = heightmap[x][y];
            if h < 0.25 {
                map[x][y] = '🌊'; // Water / Trench
            } else if h > 0.85 {
                map[x][y] = '🔥'; // Lava / Fusion Conduit
            } else {
                map[x][y] = '·'; // Floor tile
            }
        }
    }

    // Apply high wall boundaries
    for x in 0..width {
        for y in 0..height {
            if map[x][y] == '·' {
                if x == 0 || x == width - 1 || y == 0 || y == height - 1 {
                    map[x][y] = '▓'; // Boundary wall
                } else {
                    let h = heightmap[x][y];
                    if h > 0.65 {
                        map[x][y] = '▓'; // Peak block wall
                    }
                }
            }
        }
    }

    // Map corridors
    for p in corridors {
        if p.x >= 0 && p.x < width as i32 && p.y >= 0 && p.y < height as i32 {
            map[p.x as usize][p.y as usize] = '░';
        }
    }

    // Map rooms (3x3 squares)
    for r in rooms {
        for dx in -1..=1 {
            for dy in -1..=1 {
                let rx = r.x + dx;
                let ry = r.y + dy;
                if rx >= 0 && rx < width as i32 && ry >= 0 && ry < height as i32 {
                    map[rx as usize][ry as usize] = '◼';
                }
            }
        }
    }

    map
}

// --- PERSISTENT DISK CACHING SYSTEM ---

pub fn save_world_to_cache(world: &ProceduralWorld) {
    if let Ok(mut file) = std::fs::File::create("world_cache.dat") {
        use std::io::Write;
        let _ = writeln!(file, "{} {}", world.width, world.height);
        let _ = writeln!(file, "{}", world.rooms.len());
        for r in &world.rooms {
            let _ = writeln!(file, "{} {}", r.x, r.y);
        }
        let _ = writeln!(file, "{}", world.corridor_paths.len());
        for path in &world.corridor_paths {
            let _ = writeln!(file, "{}", path.len());
            for p in path {
                let _ = writeln!(file, "{} {}", p.x, p.y);
            }
        }
    }
}

pub fn load_world_from_cache() -> Option<ProceduralWorld> {
    if let Ok(content) = std::fs::read_to_string("world_cache.dat") {
        let mut lines = content.lines();
        let dims_line = lines.next()?;
        let dims: Vec<&str> = dims_line.split_whitespace().collect();
        let width: usize = dims.get(0)?.parse().ok()?;
        let height: usize = dims.get(1)?.parse().ok()?;

        let num_rooms_line = lines.next()?;
        let num_rooms: usize = num_rooms_line.parse().ok()?;
        let mut rooms = Vec::new();
        for _ in 0..num_rooms {
            let r_line_str = lines.next()?;
            let r_line: Vec<&str> = r_line_str.split_whitespace().collect();
            let rx: i32 = r_line.get(0)?.parse().ok()?;
            let ry: i32 = r_line.get(1)?.parse().ok()?;
            rooms.push(Point { x: rx, y: ry });
        }

        let num_paths_line = lines.next()?;
        let num_paths: usize = num_paths_line.parse().ok()?;
        let mut corridor_paths = Vec::new();
        for _ in 0..num_paths {
            let len_line_str = lines.next()?;
            let len: usize = len_line_str.parse().ok()?;
            let mut path = Vec::new();
            for _ in 0..len {
                let p_line_str = lines.next()?;
                let p_line: Vec<&str> = p_line_str.split_whitespace().collect();
                let px: i32 = p_line.get(0)?.parse().ok()?;
                let py: i32 = p_line.get(1)?.parse().ok()?;
                path.push(Point { x: px, y: py });
            }
            corridor_paths.push(path);
        }

        let heightmap = generate_heightmap(width, height, 1337);
        let mut all_corridors = Vec::new();
        for p in &corridor_paths {
            all_corridors.extend(p.clone());
        }
        let unicode_map = generate_unicode_map(&heightmap, &rooms, &all_corridors);

        Some(ProceduralWorld {
            width,
            height,
            heightmap,
            rooms,
            corridor_paths,
            unicode_map,
        })
    } else {
        None
    }
}

// --- SYSTEMS ---

/// System that handles Android lifecycle and window focus changes to manage memory constraints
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
                    wireframe.vertices.shrink_to_fit();
                    wireframe.indices.shrink_to_fit();
                }
            }
        }
    }
}

/// Dijkstra/A* path-based drone movement system traversing smoothed corridors
pub fn drone_patrol_system(
    time: Res<Time>,
    lifecycle_state: Res<AppLifecycleState>,
    world: Res<ProceduralWorld>,
    mut query: Query<(&mut Transform, &SecurityDrone, &mut EnemyPathfinder)>,
) {
    if lifecycle_state.is_suspended {
        return;
    }
    for (mut transform, drone, mut pathfinder) in query.iter_mut() {
        if pathfinder.path.is_empty() {
            if !world.rooms.is_empty() {
                // Navigate to next room cycling through list
                let next_idx = (pathfinder.target_room_index + 1) % world.rooms.len();
                let current_p = Point {
                    x: transform.translation.x.round() as i32,
                    y: transform.translation.z.round() as i32,
                };
                let target_p = world.rooms[next_idx];
                if let Some(path) = astar_path(current_p, target_p, &world.heightmap) {
                    pathfinder.path = smooth_path(&path, 3);
                    pathfinder.current_index = 0;
                    pathfinder.target_room_index = next_idx;
                }
            }
        }

        if !pathfinder.path.is_empty() {
            let next_target = pathfinder.path[pathfinder.current_index];
            let target_pos = Vec3::new(next_target.x as f32, drone.flight_altitude, next_target.y as f32);
            let dir = target_pos - transform.translation;
            let dist = dir.length();
            if dist < 0.25 {
                pathfinder.current_index += 1;
                if pathfinder.current_index >= pathfinder.path.len() {
                    pathfinder.path.clear();
                }
            } else {
                let speed = pathfinder.speed;
                let step = dir.normalize() * speed * time.delta_seconds();
                transform.translation += step.clamp_length_max(dist);
            }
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
    if lifecycle_state.is_suspended {
        return;
    }
    let mut alert_count = 0;
    if let Ok(player_transform) = player_query.get_single() {
        for (drone_transform, mut drone) in drone_query.iter_mut() {
            let distance = player_transform.translation.distance(drone_transform.translation);
            if distance <= drone.detection_radius {
                drone.current_state = DroneBehaviorState::Alert;
                alert_count += 1;
            } else {
                drone.current_state = DroneBehaviorState::Patrol;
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
    if lifecycle_state.is_suspended {
        return;
    }
    for mut wireframe in query.iter_mut() {
        if wireframe.is_dirty {
            for vertex in wireframe.vertices.iter_mut() {
                vertex.y += 0.005;
            }
            wireframe.is_dirty = false;
        }
    }
}

/// Highly optimized vector-style WGPU HUD rendering system
/// Draws wireframe lines for objective markers and player's willpower gauge
/// Reuses wireframe vertex buffers in-place to minimize garbage and memory overhead on Android
pub fn wgpu_hud_system(
    lifecycle_state: Res<AppLifecycleState>,
    player_query: Query<&Player>,
    node_query: Query<&Transform, With<WillpowerCouplingNode>>,
    mut hud_query: Query<(&mut VectorWireframe, &WgpuVectorHud)>,
) {
    if lifecycle_state.is_suspended {
        return;
    }
    let player = if let Ok(p) = player_query.get_single() { p } else { return; };
    
    for (mut wireframe, hud) in hud_query.iter_mut() {
        if !hud.is_active {
            continue;
        }
        
        // Clear existing buffers while preserving allocated capacity to avoid memory reallocations
        wireframe.vertices.clear();
        wireframe.indices.clear();

        // 1. Draw willpower circular ring / gauge lines
        // A segment-based concentric ring styled purely as vector wireframes
        let wp_pct = (player.willpower_integrity / 100.0).clamp(0.0, 1.0);
        let center = Vec3::new(-0.8, -0.6, -1.5); // Bottom left in camera space
        let radius = 0.25 * hud.scale;
        
        // Dynamic segments depending on willpower level to optimize memory
        let segments = 12;
        let active_segments = (segments as f32 * wp_pct).round() as i32;

        for i in 0..=segments {
            let angle = (i as f32 / segments as f32) * 2.0 * std::f32::consts::PI;
            let x = center.x + angle.cos() * radius;
            let y = center.y + angle.sin() * radius;
            wireframe.vertices.push(Vec3::new(x, y, center.z));
        }

        // Draw outer wireframe tick lines
        for i in 0..segments {
            wireframe.indices.push(i as u32);
            wireframe.indices.push((i + 1) as u32);
        }

        // Add an inner core ring representing active willpower charge level
        let inner_radius = radius * 0.7 * wp_pct;
        let inner_start_idx = wireframe.vertices.len() as u32;
        
        for i in 0..active_segments {
            let angle = (i as f32 / segments as f32) * 2.0 * std::f32::consts::PI;
            let x = center.x + angle.cos() * inner_radius;
            let y = center.y + angle.sin() * inner_radius;
            wireframe.vertices.push(Vec3::new(x, y, center.z));
        }

        for i in 0..active_segments {
            if i + 1 < active_segments {
                wireframe.indices.push(inner_start_idx + i as u32);
                wireframe.indices.push(inner_start_idx + (i + 1) as u32);
            }
        }

        // 2. Draw Objective tracking pointer wireframe
        // Point toward the nearest WillpowerCouplingNode
        let mut nearest_node_pos = None;
        let mut min_dist = f32::MAX;
        let player_pos = Vec3::new(player.grid_x as f32, 1.2, player.grid_y as f32);

        for node_transform in node_query.iter() {
            let dist = player_pos.distance(node_transform.translation);
            if dist < min_dist {
                min_dist = dist;
                nearest_node_pos = Some(node_transform.translation);
            }
        }

        if let Some(target_pos) = nearest_node_pos {
            // Direction to target
            let to_target = (target_pos - player_pos).normalize();
            
            // Draw a high-contrast tracking reticle diamond in front of screen space
            let reticle_center = Vec3::new(0.0, 0.4, -1.2); // Mid-upper screen HUD coordinate
            let reticle_start_idx = wireframe.vertices.len() as u32;
            let r_size = 0.08 * hud.scale;

            // Diamond corners
            wireframe.vertices.push(reticle_center + Vec3::new(0.0, r_size, 0.0));     // Top
            wireframe.vertices.push(reticle_center + Vec3::new(-r_size, 0.0, 0.0));   // Left
            wireframe.vertices.push(reticle_center + Vec3::new(0.0, -r_size, 0.0));    // Bottom
            wireframe.vertices.push(reticle_center + Vec3::new(r_size, 0.0, 0.0));     // Right

            // Compass indicator needle pointing to objective (angle offset)
            let needle_angle = to_target.z.atan2(to_target.x);
            let needle_length = r_size * 1.5;
            let needle_tip = reticle_center + Vec3::new(needle_angle.cos() * needle_length, needle_angle.sin() * needle_length, 0.0);
            wireframe.vertices.push(needle_tip);

            // Connect Diamond corners
            wireframe.indices.extend_from_slice(&[
                reticle_start_idx, reticle_start_idx + 1,
                reticle_start_idx + 1, reticle_start_idx + 2,
                reticle_start_idx + 2, reticle_start_idx + 3,
                reticle_start_idx + 3, reticle_start_idx,
                
                // Draw arrow pointer/needle connection
                reticle_start_idx + 2, reticle_start_idx + 4
            ]);
        }

        wireframe.is_dirty = true;
    }
}

/// Direct WGPU buffer mapping simulating physical GPU handles
pub fn wgpu_indexed_render_system(
    mut stats: ResMut<WgpuRenderStats>,
    mut query: Query<(Entity, &mut VectorWireframe, Option<&mut GPUMeshBuffers>), Added<VectorWireframe>>,
    mut commands: Commands,
) {
    for (entity, mut wireframe, gpu_buffers) in query.iter_mut() {
        if gpu_buffers.is_none() {
            let v_count = wireframe.vertices.len();
            let i_count = wireframe.indices.len();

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
            stats.draw_calls_saved += 1;

            wireframe.is_dirty = false;
        }
    }
}

// Android-specific optimization: chunk-based tile generation updating visibility based on range
pub fn chunk_visibility_system(
    player_query: Query<&Transform, With<Player>>,
    mut tile_query: Query<(&mut Visibility, &LevelVoxelTile)>,
) {
    if let Ok(player_transform) = player_query.get_single() {
        let player_pos = player_transform.translation;
        let c_x = player_pos.x;
        let c_z = player_pos.z;
        let render_radius = 12.0;

        for (mut visibility, tile) in tile_query.iter_mut() {
            let dx = tile.x as f32 - c_x;
            let dz = tile.z as f32 - c_z;
            let dist = (dx * dx + dz * dz).sqrt();
            if dist < render_radius {
                *visibility = Visibility::Visible;
            } else {
                *visibility = Visibility::Hidden;
            }
        }
    }
}

// --- Chunk-Based Generation and Management System ---

pub const CHUNK_SIZE: i32 = 8;

#[derive(Component, Debug, Reflect)]
#[reflect(Component)]
pub struct ChunkMember {
    pub chunk_x: i32,
    pub chunk_z: i32,
}

#[derive(Resource, Default, Debug)]
pub struct ChunkManager {
    pub loaded_chunks: std::collections::HashSet<(i32, i32)>,
}

pub fn spawn_chunk_geometry(
    world: &ProceduralWorld,
    commands: &mut Commands,
    cx: i32,
    cz: i32,
) {
    let x_start = cx * CHUNK_SIZE;
    let x_end = (cx + 1) * CHUNK_SIZE;
    let z_start = cz * CHUNK_SIZE;
    let z_end = (cz + 1) * CHUNK_SIZE;

    // 1. Render semi-transparent voxel heights as Heatmap grid blocks inside this chunk's bounds
    for x in x_start..x_end {
        for z in z_start..z_end {
            if x >= 0 && x < world.width as i32 && z >= 0 && z < world.height as i32 {
                let h = world.heightmap[x as usize][z as usize];
                let tx = x;
                let tz = z;

                let color = if h < 0.25 {
                    [0.0, 0.2, 0.9, 0.3] // Water blue
                } else if h > 0.85 {
                    [1.0, 0.1, 0.0, 0.4] // Lava red
                } else if h > 0.65 {
                    [0.8, 0.5, 0.0, 0.3] // Wall amber
                } else {
                    [0.4, 0.4, 0.4, 0.1] // Ground
                };

                let vertices = vec![
                    Vec3::new(tx as f32 - 0.4, h * 1.5, tz as f32 - 0.4),
                    Vec3::new(tx as f32 + 0.4, h * 1.5, tz as f32 - 0.4),
                    Vec3::new(tx as f32 + 0.4, h * 1.5, tz as f32 + 0.4),
                    Vec3::new(tx as f32 - 0.4, h * 1.5, tz as f32 + 0.4),
                ];
                let indices = vec![0, 1, 1, 2, 2, 3, 3, 0];

                commands.spawn((
                    LevelVoxelTile { x: tx, z: tz },
                    VectorWireframe {
                        vertices,
                        indices,
                        color_rgba: color,
                        is_dirty: true,
                    },
                    ChunkMember { chunk_x: cx, chunk_z: cz },
                ));
            }
        }
    }

    // 2. Render corridor paths starting in this chunk
    for path in &world.corridor_paths {
        if !path.is_empty() {
            let start_point = path[0];
            if start_point.x >= x_start as usize && start_point.x < x_end as usize
                && start_point.y >= z_start as usize && start_point.y < z_end as usize
            {
                let mut vertices = Vec::new();
                let mut indices = Vec::new();
                for (idx, p) in path.iter().enumerate() {
                    let h = world.heightmap[p.x as usize][p.y as usize];
                    vertices.push(Vec3::new(p.x as f32, h * 1.5, p.y as f32));
                    if idx > 0 {
                        indices.push((idx - 1) as u32);
                        indices.push(idx as u32);
                    }
                }
                commands.spawn((
                    LevelVoxelTile { x: start_point.x as i32, z: start_point.y as i32 },
                    VectorWireframe {
                        vertices,
                        indices,
                        color_rgba: [0.0, 0.7, 1.0, 1.0], // Blue-cyan corridor
                        is_dirty: true,
                    },
                    ChunkMember { chunk_x: cx, chunk_z: cz },
                ));
            }
        }
    }

    // 3. Render rooms if room center resides in this chunk
    for r in &world.rooms {
        if r.x >= x_start as usize && r.x < x_end as usize
            && r.y >= z_start as usize && r.y < z_end as usize
        {
            let rx = r.x as f32;
            let rz = r.y as f32;
            let rh = world.heightmap[r.x as usize][r.y as usize] * 1.5;
            let box_size = 1.2;

            let vertices = vec![
                Vec3::new(rx - box_size, rh, rz - box_size),
                Vec3::new(rx + box_size, rh, rz - box_size),
                Vec3::new(rx + box_size, rh, rz + box_size),
                Vec3::new(rx - box_size, rh, rz + box_size),
                Vec3::new(rx - box_size, rh + 1.5, rz - box_size),
                Vec3::new(rx + box_size, rh + 1.5, rz - box_size),
                Vec3::new(rx + box_size, rh + 1.5, rz + box_size),
                Vec3::new(rx - box_size, rh + 1.5, rz + box_size),
            ];

            let indices = vec![
                0, 1, 1, 2, 2, 3, 3, 0,
                4, 5, 5, 6, 6, 7, 7, 4,
                0, 4, 1, 5, 2, 6, 3, 7
            ];

            commands.spawn((
                LevelVoxelTile { x: r.x as i32, z: r.y as i32 },
                VectorWireframe {
                    vertices,
                    indices,
                    color_rgba: [0.0, 1.0, 0.3, 1.0], // Neon green room box
                    is_dirty: true,
                },
                ChunkMember { chunk_x: cx, chunk_z: cz },
            ));
        }
    }
}

pub fn chunk_management_system(
    player_query: Query<&Transform, With<Player>>,
    world: Res<ProceduralWorld>,
    mut chunk_manager: ResMut<ChunkManager>,
    mut commands: Commands,
    member_query: Query<(Entity, &ChunkMember)>,
) {
    if let Ok(player_transform) = player_query.get_single() {
        let player_pos = player_transform.translation;
        let px = player_pos.x;
        let pz = player_pos.z;

        let current_chunk_x = (px / CHUNK_SIZE as f32).floor() as i32;
        let current_chunk_z = (pz / CHUNK_SIZE as f32).floor() as i32;

        let mut desired_chunks = std::collections::HashSet::new();
        // Load chunks in a 3x3 window around player's current chunk
        for dx in -1..=1 {
            for dz in -1..=1 {
                let cx = current_chunk_x + dx;
                let cz = current_chunk_z + dz;
                let max_chunks = (world.width as i32 + CHUNK_SIZE - 1) / CHUNK_SIZE;
                if cx >= 0 && cx < max_chunks && cz >= 0 && cz < max_chunks {
                    desired_chunks.insert((cx, cz));
                }
            }
        }

        // 1. Despawn chunks no longer visible/desired
        let to_unload: Vec<(i32, i32)> = chunk_manager
            .loaded_chunks
            .iter()
            .filter(|c| !desired_chunks.contains(c))
            .cloned()
            .collect();

        for chunk in to_unload {
            for (entity, member) in member_query.iter() {
                if member.chunk_x == chunk.0 && member.chunk_z == chunk.1 {
                    commands.entity(entity).despawn_recursive();
                }
            }
            chunk_manager.loaded_chunks.remove(&chunk);
        }

        // 2. Spawn newly visible/desired chunks
        for chunk in desired_chunks {
            if !chunk_manager.loaded_chunks.contains(&chunk) {
                spawn_chunk_geometry(&world, &mut commands, chunk.0, chunk.1);
                chunk_manager.loaded_chunks.insert(chunk);
            }
        }
    }
}

// Debug & Hotkey Handler system (regenerate world with 'G')
pub fn debug_hotkey_system(
    keyboard_input: Res<ButtonInput<KeyCode>>,
    mut world: ResMut<ProceduralWorld>,
    mut commands: Commands,
    tiles: Query<Entity, With<LevelVoxelTile>>,
    wireframes: Query<Entity, With<VectorWireframe>>,
    mut chunk_manager: ResMut<ChunkManager>,
) {
    if keyboard_input.just_pressed(KeyCode::KeyG) {
        info!("'G' Key Triggered: Regenerating isometric level procedurally...");
        let new_seed = (std::time::SystemTime::now()
            .duration_since(std::time::UNIX_EPOCH)
            .unwrap_or_default()
            .as_millis() & 0xffffffff) as u32;

        let width = 32;
        let height = 32;
        let heightmap = generate_heightmap(width, height, new_seed);
        let rooms = find_best_room_positions(&heightmap, 6, 6.0);
        let connections = connect_rooms(&rooms, &heightmap);
        let mut corridor_paths = Vec::new();
        let mut all_corridors = Vec::new();

        for &(p1, p2) in &connections {
            if let Some(path) = astar_path(p1, p2, &heightmap) {
                let smoothed = smooth_path(&path, 4);
                all_corridors.extend(smoothed.clone());
                corridor_paths.push(smoothed);
            }
        }

        let unicode_map = generate_unicode_map(&heightmap, &rooms, &all_corridors);

        *world = ProceduralWorld {
            width,
            height,
            heightmap,
            rooms,
            corridor_paths,
            unicode_map,
        };

        save_world_to_cache(&world);

        // Despawn old procedural geometry
        for entity in tiles.iter() {
            commands.entity(entity).despawn_recursive();
        }
        for entity in wireframes.iter() {
            commands.entity(entity).despawn_recursive();
        }

        // Reset chunks to force regeneration around player's location
        chunk_manager.loaded_chunks.clear();

        // Spawn fresh environment level meshes
        spawn_level_geometry(&world, &mut commands);
    }
}

// Spawns the visual voxel blocks and vector wireframes representing the level
fn spawn_level_geometry(world: &ProceduralWorld, _commands: &mut Commands) {
    // Print Unicode layer representation into logs as pixel flesh preview
    info!("--- UNICODE LEVEL MAP LAYER ---");
    for row in &world.unicode_map {
        let line: String = row.iter().collect();
        info!("{}", line);
    }
}

/// Startup system to initialize and register default entities for procedural level loading
pub fn setup_game_world_entities(mut commands: Commands, world: Res<ProceduralWorld>) {
    // Spawn Player Entity
    commands.spawn((
        Player {
            willpower_integrity: 100.0,
            detected_alpha_waves: 0.85,
            grid_x: 16,
            grid_y: 16,
        },
        Transform::from_xyz(16.0, 1.2, 16.0),
        VectorWireframe {
            vertices: vec![
                Vec3::new(-0.5, 0.0, -0.5),
                Vec3::new(0.5, 0.0, -0.5),
                Vec3::new(0.5, 0.0, 0.5),
                Vec3::new(-0.5, 0.0, 0.5),
            ],
            indices: vec![0, 1, 1, 2, 2, 3, 3, 0],
            color_rgba: [1.0, 1.0, 1.0, 1.0], // White player box
            is_dirty: true,
        }
    ));

    // Spawn Security Patrol Drones centered on different rooms
    for (idx, r) in world.rooms.iter().skip(1).enumerate() {
        commands.spawn((
            SecurityDrone {
                identification_id: 100 + idx as u32,
                rotation_speed: 1.5,
                detection_radius: 4.5,
                current_state: DroneBehaviorState::Patrol,
                flight_altitude: 1.8,
            },
            EnemyPathfinder {
                path: Vec::new(),
                current_index: 0,
                speed: 1.8,
                target_room_index: idx,
            },
            Transform::from_xyz(r.x as f32, 1.8, r.y as f32),
            VectorWireframe {
                vertices: vec![
                    Vec3::new(0.0, 0.3, 0.0),
                    Vec3::new(-0.3, -0.3, -0.3),
                    Vec3::new(0.3, -0.3, -0.3),
                    Vec3::new(0.0, -0.3, 0.3),
                ],
                indices: vec![0, 1, 0, 2, 0, 3, 1, 2, 2, 3, 3, 1],
                color_rgba: [1.0, 0.1, 0.1, 1.0], // Threat red spikes
                is_dirty: true,
            }
        ));
    }

    // Spawn Nanobots / upgrades and WillpowerCouplingNodes
    for (idx, &r) in world.rooms.iter().enumerate() {
        commands.spawn((
            NanobotEntity {
                charge_level: 1.0,
                wavelength: 520.0,
            },
            Transform::from_xyz(r.x as f32, 1.0, r.y as f32),
            VectorWireframe {
                vertices: vec![
                    Vec3::new(0.0, 0.2, 0.0),
                    Vec3::new(-0.2, -0.2, 0.0),
                    Vec3::new(0.2, -0.2, 0.0),
                ],
                indices: vec![0, 1, 1, 2, 2, 0],
                color_rgba: [0.0, 0.8, 1.0, 1.0], // cyber neon blue
                is_dirty: true,
            }
        ));

        // Spawn a tactical willpower coupling node for objective tracking in non-starting rooms
        if idx > 0 {
            commands.spawn((
                WillpowerCouplingNode {
                    frequency_hz: 440.0 + (idx as f32 * 20.0),
                    integrity: 100.0,
                    connection_range: 8.0,
                },
                Transform::from_xyz(r.x as f32, 1.5, r.y as f32),
                VectorWireframe {
                    vertices: vec![
                        Vec3::new(0.0, 0.3, 0.0),
                        Vec3::new(-0.25, 0.0, -0.25),
                        Vec3::new(0.25, 0.0, -0.25),
                        Vec3::new(0.25, 0.0, 0.25),
                        Vec3::new(-0.25, 0.0, 0.25),
                        Vec3::new(0.0, -0.3, 0.0),
                    ],
                    indices: vec![
                        0, 1, 0, 2, 0, 3, 0, 4,
                        5, 1, 5, 2, 5, 3, 5, 4,
                        1, 2, 2, 3, 3, 4, 4, 1
                    ],
                    color_rgba: [0.0, 1.0, 0.5, 1.0], // Glowing neon green
                    is_dirty: true,
                }
            ));
        }
    }

    // Spawn minimal vector-style HUD entity optimizing memory overhead via pre-allocated capacities
    commands.spawn((
        WgpuVectorHud {
            scale: 1.0,
            opacity: 0.95,
            is_active: true,
        },
        VectorWireframe {
            vertices: Vec::with_capacity(64),
            indices: Vec::with_capacity(128),
            color_rgba: [0.0, 1.0, 0.8, 0.9], // Cyber neon cyan-green
            is_dirty: true,
        },
    ));

    // Initialize physical Level Geometry (corridors, voxel tiles, etc.)
    spawn_level_geometry(&world, &mut commands);
}

// --- Bevy Engine Android Plugin Setup ---

pub struct NanoPunkEnginePlugin;

impl Plugin for NanoPunkEnginePlugin {
    fn build(&self, app: &mut App) {
        // Register core built-in resources and registries
        app.insert_resource(SecurityThreatLevel::default())
            .insert_resource(AppLifecycleState::default())
            .insert_resource(WgpuRenderStats::default())
            .insert_resource(ProceduralWorld::default())
            .insert_resource(ChunkManager::default())
            
            // Register new advanced technology resources
            .insert_resource(optical_effects::QualitySettings::default())
            .insert_resource(performance_monitor::PerformanceMetrics::default())
            .insert_resource(debug_overlay::DebugOverlayState::default())
            .insert_resource(genetic_evolution::FactionGeneticsPool::default())
            .insert_resource(interact_prompt_system::ProximityPromptUI::default())
            
            // Register interaction events
            .add_event::<interaction_system::InteractionCompletedEvent>()
            
            // Register Bevy reflection registries
            .register_type::<Player>()
            .register_type::<SecurityDrone>()
            .register_type::<WillpowerCouplingNode>()
            .register_type::<NanobotEntity>()
            .register_type::<WorldGeometry>()
            .register_type::<WgpuVectorHud>()
            .register_type::<VectorWireframe>()
            .register_type::<GPUMeshBuffers>()
            .register_type::<EnemyPathfinder>()
            .register_type::<LevelVoxelTile>()
            .register_type::<ChunkMember>()
            
            // Add custom shader blitting compute/render plugins
            .add_plugins(voxel_rendering::VoxelRenderPlugin)
            
            // Add startup pipelines
            .add_systems(Startup, (
                setup_game_world_entities,
                debug_overlay::setup_debug_ui_overlay_system,
                optical_effects::configure_initial_hardware_profile_system,
            ))
            
            // Add comprehensive system updates
            .add_systems(Update, (
                // Existing wireframe core
                android_lifecycle_system,
                drone_patrol_system,
                threat_monitoring_system,
                wireframe_projection_system,
                wgpu_hud_system,
                wgpu_indexed_render_system,
                chunk_visibility_system,
                chunk_management_system,
                debug_hotkey_system,
                
                // Fractal Mutation & Optical effects
                fractal_generation::fractal_mutator_system,
                optical_effects::adaptive_performance_throttle_system,
                
                // Outlast-style interaction mechanics
                interaction_system::player_interaction_system,
                interact_prompt_system::interact_prompt_system,
                distraction_system::player_throw_distraction_system,
                distraction_system::distraction_physics_system,
                distraction_system::drone_lure_alert_system,
                
                // Evolutionary AI & Faction behaviors
                genetic_evolution::faction_evolution_cycle_system,
                faction_behavior::faction_behavior_adaptation_system,
                
                // Diagnostics telemetry & Debug overrides
                performance_monitor::runtime_performance_monitoring_system,
                debug_overlay::debug_hotkeys_system,
                debug_overlay::update_debug_metrics_hud_system,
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
