// voxel_ray_march.wgsl
// GPU-based Ray Marching and Fractal Generation compute shader.
// Optimized for Bevy / WGPU and running on Android mobile devices (Vulkan/GLES3).

// --- Uniform & Binding Definitions ---

struct CameraUniforms {
    view_proj: mat4x4<f32>,
    inv_view_proj: mat4x4<f32>,
    camera_pos: vec3<f32>,
    time: f32,
    viewport_size: vec2<f32>,
    quality_level: u32, // 0: Low, 1: Medium, 2: High
};

struct FractalParams {
    power: f32,            // Power parameter for Mandelbulb (standard = 8.0)
    iterations: u32,       // 10-20 iterations based on dynamic quality
    julia_seed: vec4<f32>, // Dynamic seed vector for the Julia fractal deformation
    mutation_rate: f32,    // Controls how quickly the fractal shifts over time
    insanity_radius: f32,  // Affects the intensity of insanity distortion
};

struct VoxelChunkData {
    dimensions: vec3<u32>, // e.g., 128x128x128 octree bounds
    voxel_size: f32,
    padding: f32,
    grid: array<u32>,      // Bitfield representation for octree voxel structures
};

@group(0) @binding(0) var<uniform> camera: CameraUniforms;
@group(0) @binding(1) var<uniform> fractals: FractalParams;
@group(0) @binding(2) var<storage, read> chunk: VoxelChunkData;
@group(0) @binding(3) var out_texture: texture_storage_2d<rgba8unorm, write>;

// --- Mathematical & Noise Helpers ---

// A hash-based pseudo-random noise generator for caustics and grain
fn hash3(p: vec3<f32>) -> f32 {
    let s = sin(dot(p, vec3<f32>(127.1, 311.7, 74.7))) * 43758.5453123;
    return fract(s);
}

// Cubic Hermite Interpolation for smooth Perlin Noise
fn smooth_noise(p: vec3<f32>) -> f32 {
    let i = floor(p);
    let f = fract(p);
    let u = f * f * (3.0 - 2.0 * f);

    return mix(
        mix(mix(hash3(i + vec3<f32>(0.0, 0.0, 0.0)), hash3(i + vec3<f32>(1.0, 0.0, 0.0)), u.x),
            mix(hash3(i + vec3<f32>(0.0, 1.0, 0.0)), hash3(i + vec3<f32>(1.0, 1.0, 0.0)), u.x), u.y),
        mix(mix(hash3(i + vec3<f32>(0.0, 0.0, 1.0)), hash3(i + vec3<f32>(1.0, 0.0, 1.0)), u.x),
            mix(hash3(i + vec3<f32>(0.0, 1.0, 1.0)), hash3(i + vec3<f32>(1.0, 1.0, 1.0)), u.x), u.y), u.z
    );
}

// Simple periodic caustic pattern helper
fn get_caustic_intensity(pos: vec3<f32>) -> f32 {
    let speed = camera.time * 2.2;
    let scale = 1.8;
    let n1 = smooth_noise(pos * scale + vec3<f32>(speed, 0.0, speed * 0.5));
    let n2 = smooth_noise(pos * scale * 1.5 - vec3<f32>(0.0, speed * 0.8, speed));
    return pow(mix(n1, n2, 0.5), 3.0) * 1.5;
}

// --- FRACTAL DISTANCE ESTIMATOR FUNCTIONS ---

// 1. Mandelbulb (3D generalization of Mandelbrot set)
// Computes estimated distance using trigonometric spherical coordinates mapping
fn mandelbulb_distance(pos: vec3<f32>, iterations: u32) -> f32 {
    var z = pos;
    var dr = 1.0;
    var r = 0.0;
    let power = fractals.power;

    for (var i: u32 = 0u; i < iterations; i = i + 1u) {
        r = length(z);
        if (r > 2.0) {
            break;
        }

        // Spherical coordinate transformation
        var theta = acos(z.z / r);
        var phi = atan2(z.y, z.x);
        dr = pow(r, power - 1.0) * power * dr + 1.0;

        // Scale and rotate
        let zr = pow(r, power);
        theta = theta * power;
        phi = phi * power;

        // Convert back to cartesian with time-based mutation offset
        z = zr * vec3<f32>(sin(theta) * cos(phi), sin(phi) * sin(theta), cos(theta)) + pos;
    }
    return 0.5 * log(r) * r / dr;
}

// 2. Julia Set (3D Quaternion slice of 4D space)
// Incorporates the dynamic seed and camera time to drive organic mutations
fn julia_distance(pos: vec3<f32>, seed: vec4<f32>) -> f32 {
    var z = vec4<f32>(pos, 0.0);
    var dr2 = 1.0;
    var r2 = 0.0;

    for (var i: u32 = 0u; i < fractals.iterations; i = i + 1u) {
        r2 = dot(z, z);
        if (r2 > 4.0) {
            break;
        }

        // Quaternion squaring operation (z = z^2 + seed)
        let next_z = vec4<f32>(
            z.x * z.x - z.y * z.y - z.z * z.z - z.w * z.w,
            2.0 * z.x * z.y,
            2.0 * z.x * z.z,
            2.0 * z.x * z.w
        ) + seed;

        // Derivative update for distance bounds approximation
        dr2 = 4.0 * r2 * dr2;
        z = next_z;
    }
    return 0.25 * sqrt(r2 / dr2) * log(r2);
}

// 3. Menger Sponge (Recursive structural corridors fractal)
fn menger_sponge_distance(pos: vec3<f32>) -> f32 {
    // Basic infinite box setup
    var d = length(max(abs(pos) - vec3<f32>(1.0), vec3<f32>(0.0))) - 0.02;
    var s = 1.0;

    for (var m: i32 = 0; m < 4; m = m + 1) {
        let a = fract(pos * s * 0.5) * 2.0 - 1.0;
        s = s * 3.0;
        let r = abs(1.0 - 3.0 * abs(a));

        let da = max(r.x, r.y);
        let db = max(r.y, r.z);
        let dc = max(r.z, r.x);
        let c_dist = (min(da, min(db, dc)) - 1.0) / s;

        d = max(d, -c_dist);
    }
    return d;
}

// --- WORLD DISTANCE FUNCTION (Octree/Voxel + Fractals) ---

struct MapResult {
    dist: f32,
    material_id: u32,
};

fn scene_map(pos: vec3<f32>) -> MapResult {
    // Voxel bounds and chunk grid intersections
    let bounds = vec3<f32>(chunk.dimensions) * chunk.voxel_size * 0.5;
    let bounding_box_dist = length(max(abs(pos) - bounds, vec3<f32>(0.0)));

    // Fallback: if far outside bounding grid, skip fractal mapping
    if (bounding_box_dist > 1.5) {
        return MapResult(bounding_box_dist, 0u);
    }

    // Evaluate fractals
    let mb_dist = mandelbulb_distance(pos * 0.8, fractals.iterations);
    let julia_dist_val = julia_distance(pos * 1.2, fractals.julia_seed);
    let menger_dist = menger_sponge_distance(pos * 0.5);

    // Dynamic blend based on local Perlin noise representing insanity corruption
    let mix_factor = smooth_noise(pos * 0.3 + vec3<f32>(camera.time * fractals.mutation_rate));
    let blended_fractal = mix(mb_dist, julia_dist_val, mix_factor);

    // Carve structured menger corridors into the organic blended fractal
    let final_dist = max(blended_fractal, -menger_dist);

    var mat_id = 1u; // 1: Cyber-Mandelbulb, 2: Julia neon, 3: Menger sponge structure
    if (mix_factor > 0.5) {
        mat_id = 2u;
    }
    if (menger_dist < 0.01) {
        mat_id = 3u;
    }

    return MapResult(final_dist, mat_id);
}

// Estimating local scene normal based on central differences gradient
fn estimate_normal(pos: vec3<f32>) -> vec3<f32> {
    let epsilon = 0.0005;
    let dx = vec3<f32>(epsilon, 0.0, 0.0);
    let dy = vec3<f32>(0.0, epsilon, 0.0);
    let dz = vec3<f32>(0.0, 0.0, epsilon);

    let nx = scene_map(pos + dx).dist - scene_map(pos - dx).dist;
    let ny = scene_map(pos + dy).dist - scene_map(pos - dy).dist;
    let nz = scene_map(pos + dz).dist - scene_map(pos - dz).dist;

    return normalize(vec3<f32>(nx, ny, nz));
}

// --- OPTICAL EFFECTS: REFLECTION, REFRACTION & FRESNEL ---

// Fresnel Schlick approximation (Angle-based reflectivity mapping)
fn fresnel_schlick(cos_theta: f32, f0: vec3<f32>) -> vec3<f32> {
    return f0 + (1.0 - f0) * pow(clamp(1.0 - cos_theta, 0.0, 1.0), 5.0);
}

// Snell's Law vector calculation for light bending (IOR refractive index transitions)
fn refract_ray(ray_dir: vec3<f32>, normal: vec3<f32>, ior: f32) -> vec3<f32> {
    let cosi = clamp(dot(ray_dir, normal), -1.0, 1.0);
    var etai = 1.0;
    var etat = ior;
    var n = normal;

    if (cosi < 0.0) {
        // Ray entering object
        n = -normal;
    } else {
        // Ray exiting object
        etai = ior;
        etat = 1.0;
    }

    let eta = etai / etat;
    let k = 1.0 - eta * eta * (1.0 - cosi * cosi);

    if (k < 0.0) {
        // Total internal reflection (refract vector fails, reflect fallback)
        return reflect(ray_dir, normal);
    } else {
        return normalize(eta * ray_dir - (eta * cosi + sqrt(k)) * n);
    }
}

// --- CORE RAY MARCHING STEPPING PIPELINE ---

struct Ray {
    origin: vec3<f32>,
    direction: vec3<f32>,
};

// Compute primary ray from screen screen coords
fn get_camera_ray(screen_pos: vec2<f32>) -> Ray {
    let ndc = vec4<f32>(
        (screen_pos.x / camera.viewport_size.x) * 2.0 - 1.0,
        1.0 - (screen_pos.y / camera.viewport_size.y) * 2.0,
        0.0,
        1.0
    );

    let target = camera.inv_view_proj * ndc;
    let ray_dir = normalize(target.xyz / target.w - camera.camera_pos);
    return Ray(camera.camera_pos, ray_dir);
}

// Trace a single ray with raymarching
fn trace_ray(ray: Ray) -> vec4<f32> {
    var t = 0.05;
    let max_t = 30.0;
    
    // Dynamic iteration counts based on hardware profile metrics
    var max_steps = 80u;
    if (camera.quality_level == 0u) {
        max_steps = 40u;
    } else if (camera.quality_level == 2u) {
        max_steps = 120u;
    }

    var hit = false;
    var pos = vec3<f32>(0.0);
    var map_res = MapResult(0.0, 0u);

    for (var i: u32 = 0u; i < max_steps; i = i + 1u) {
        pos = ray.origin + ray.direction * t;
        map_res = scene_map(pos);

        // Adaptive LOD: Increase threshold step margin based on distance to optimize speed
        let threshold = 0.001 + 0.00015 * t;

        if (map_res.dist < threshold) {
            hit = true;
            break;
        }

        t = t + map_res.dist;
        if (t >= max_t) {
            break;
        }
    }

    if (!hit) {
        // Return deep matrix space background fade
        let radial = length(ray.direction.xy);
        return vec4<f32>(0.0, 0.04 * (1.0 - radial), 0.08 * (1.0 - radial), 1.0);
    }

    // Surface Hit: Calculate primary shading, reflections, and refractions
    let normal = estimate_normal(pos);
    let view_dir = -ray.direction;
    let light_pos = vec3<f32>(5.0, 10.0, 8.0);
    let light_dir = normalize(light_pos - pos);

    // Ambient Occlusion estimate based on step proximity
    let ao_estimate = clamp(t / 8.0, 0.4, 1.0);

    // Primary vector cyber material coloring
    var base_color = vec3<f32>(0.0);
    if (map_res.material_id == 1u) {
        base_color = vec3<f32>(0.0, 1.0, 0.4); // CyberGreen Mandelbulb
    } else if (map_res.material_id == 2u) {
        base_color = vec3<f32>(0.0, 0.9, 1.0); // CyberCyan Julia Set
    } else {
        base_color = vec3<f32>(1.0, 0.6, 0.0); // CyberAmber Menger structure
    }

    // Apply caustics wave focusing overlay
    let caustics = get_caustic_intensity(pos);
    base_color = base_color + (vec3<f32>(0.2, 0.8, 0.5) * caustics * 0.25);

    // Diffuse + Specular Highlights
    let diffuse = max(dot(normal, light_dir), 0.0);
    let half_vec = normalize(light_dir + view_dir);
    let specular = pow(max(dot(normal, half_vec), 0.0), 32.0) * 0.6;

    // --- SECONDARY BOUNCES (Reflections & Refractions) ---
    var reflection_color = vec3<f32>(0.0);
    var refraction_color = vec3<f32>(0.0);
    let f0 = vec3<f32>(0.04); // Default dielectric reflectivity
    let fresnel = fresnel_schlick(max(dot(normal, view_dir), 0.0), f0);

    // Double bounce max constraint
    if (camera.quality_level > 0u) {
        // 1. Reflection Ray
        let refl_dir = reflect(ray.direction, normal);
        let refl_ray = Ray(pos + normal * 0.02, refl_dir);
        var rt = 0.02;
        var r_hit = false;
        var r_pos = vec3<f32>(0.0);
        
        for (var k: u32 = 0u; k < 25u; k = k + 1u) {
            r_pos = refl_ray.origin + refl_ray.direction * rt;
            let rd = scene_map(r_pos).dist;
            if (rd < 0.005) {
                r_hit = true;
                break;
            }
            rt = rt + rd;
            if (rt > 12.0) { break; }
        }
        
        if (r_hit) {
            reflection_color = vec3<f32>(0.1, 0.8, 0.4) * (1.0 - rt / 12.0);
        }

        // 2. Refraction Ray (IOR = 1.33: Simulated glowing glass fractal ice)
        let refr_dir = refract_ray(ray.direction, normal, 1.33);
        let refr_ray = Ray(pos - normal * 0.02, refr_dir);
        var rft = 0.02;
        var rf_hit = false;
        var rf_pos = vec3<f32>(0.0);

        for (var k: u32 = 0u; k < 20u; k = k + 1u) {
            rf_pos = refr_ray.origin + refr_ray.direction * rft;
            let rfd = scene_map(rf_pos).dist;
            if (rfd < 0.005) {
                rf_hit = true;
                break;
            }
            rft = rft + rfd;
            if (rft > 8.0) { break; }
        }

        if (rf_hit) {
            refraction_color = vec3<f32>(0.0, 0.5, 0.9) * (1.0 - rft / 8.0);
        }
    }

    // Blend components based on Fresnel mix
    let lighting = (base_color * (diffuse + 0.15) + specular) * ao_estimate;
    let final_blend = mix(lighting + refraction_color * 0.4, reflection_color * 0.8, fresnel);

    // Apply distance fogging to emphasize insane scale and dark void depth
    let fog_factor = exp(-0.06 * t);
    let shaded_color = mix(vec3<f32>(0.0, 0.01, 0.02), final_blend, fog_factor);

    return vec4<f32>(shaded_color, 1.0);
}

// --- WORKGROUP COMPUTE ENTRY POINT ---

@compute @workgroup_size(16, 16, 1)
fn main(@builtin(global_invocation_id) global_id: vec3<u32>) {
    let screen_size = vec2<u32>(camera.viewport_size);
    if (global_id.x >= screen_size.x || global_id.y >= screen_size.y) {
        return;
    }

    let screen_pos = vec2<f32>(global_id.xy);
    let ray = get_camera_ray(screen_pos);
    let color = trace_ray(ray);

    // Write computed HDR raster pixels directly to frame allocation surface
    textureStore(out_texture, global_id.xy, color);
}
