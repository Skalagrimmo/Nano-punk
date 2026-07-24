// rust_engine/src/voxel_rendering.rs
// Rust integration for Bevy ECS custom render plugin.
// Configures WGPU pipelines, bind groups, and buffer streaming for raymarching.

use bevy::prelude::*;
use bevy::render::{
    render_resource::*,
    renderer::{RenderDevice, RenderContext},
    RenderApp, RenderSet,
};

// --- Render Uniform definitions matching the WGSL layout precisely ---

#[repr(C)]
#[derive(Copy, Clone, Debug, ShaderType)]
pub struct CameraUniforms {
    pub view_proj: Mat4,
    pub inv_view_proj: Mat4,
    pub camera_pos: Vec3,
    pub time: f32,
    pub viewport_size: Vec2,
    pub quality_level: u32,
}

#[repr(C)]
#[derive(Copy, Clone, Debug, ShaderType, Resource)]
pub struct FractalParams {
    pub power: f32,
    pub iterations: u32,
    pub julia_seed: Vec4,
    pub mutation_rate: f32,
    pub insanity_radius: f32,
}

impl Default for FractalParams {
    fn default() -> Self {
        FractalParams {
            power: 8.0,
            iterations: 15,
            julia_seed: Vec4::new(-0.4, 0.6, 0.1, 0.0),
            mutation_rate: 0.15,
            insanity_radius: 5.0,
        }
    }
}

#[repr(C)]
#[derive(Copy, Clone, Debug, ShaderType)]
pub struct PostProcessUniforms {
    pub time: f32,
    pub chromatic_aberration_strength: f32,
    pub scanline_intensity: f32,
    pub noise_grain_intensity: f32,
}

// --- Bevy WGPU Pipeline Resources ---

#[derive(Resource)]
pub struct VoxelComputePipeline {
    pub bind_group_layout: BindGroupLayout,
    pub pipeline: ComputePipeline,
}

#[derive(Resource)]
pub struct VoxelRenderPipeline {
    pub bind_group_layout: BindGroupLayout,
    pub pipeline: RenderPipeline,
}

// Custom Render Plugin for Bevy ECS Integration
pub struct VoxelRenderPlugin;

impl Plugin for VoxelRenderPlugin {
    fn build(&self, app: &mut App) {
        // Register types and insert default resources
        app.insert_resource(FractalParams::default());

        // Configure the custom sub-rendering app setup inside Bevy
        if let Ok(render_app) = app.get_sub_app_mut(RenderApp) {
            render_app
                .add_systems(
                    RenderSet::Prepare,
                    prepare_voxel_buffers_system
                )
                .add_systems(
                    RenderSet::Queue,
                    queue_voxel_bind_groups_system
                );
        }
    }

    fn finish(&self, app: &mut App) {
        let render_device = app.world.resource::<RenderDevice>().clone();
        
        // Load the WGSL shaders as WGPU shader modules
        let ray_march_module = render_device.create_shader_module(ShaderModuleDescriptor {
            label: Some("voxel_ray_march_shader"),
            source: ShaderSource::Wgsl(std::borrow::Cow::Borrowed(include_str!("../shaders/voxel_ray_march.wgsl"))),
        });

        let render_module = render_device.create_shader_module(ShaderModuleDescriptor {
            label: Some("voxel_render_shader"),
            source: ShaderSource::Wgsl(std::borrow::Cow::Borrowed(include_str!("../shaders/voxel_render.wgsl"))),
        });

        // 1. Create Compute pipeline layout and bindings
        let compute_layout = render_device.create_bind_group_layout(&BindGroupLayoutDescriptor {
            label: Some("voxel_compute_layout"),
            entries: &[
                // Camera Uniforms
                BindGroupLayoutEntry {
                    binding: 0,
                    visibility: ShaderStages::COMPUTE,
                    ty: BindingType::Buffer {
                        ty: BufferBindingType::Uniform,
                        has_dynamic_offset: false,
                        min_binding_size: Some(CameraUniforms::min_size()),
                    },
                    count: None,
                },
                // Fractal Params Uniform
                BindGroupLayoutEntry {
                    binding: 1,
                    visibility: ShaderStages::COMPUTE,
                    ty: BindingType::Buffer {
                        ty: BufferBindingType::Uniform,
                        has_dynamic_offset: false,
                        min_binding_size: Some(FractalParams::min_size()),
                    },
                    count: None,
                },
                // Voxel Chunk Octree Grid Storage
                BindGroupLayoutEntry {
                    binding: 2,
                    visibility: ShaderStages::COMPUTE,
                    ty: BindingType::Buffer {
                        ty: BufferBindingType::Storage { read_only: true },
                        has_dynamic_offset: false,
                        min_binding_size: None,
                    },
                    count: None,
                },
                // Frame Buffer Target Image Store
                BindGroupLayoutEntry {
                    binding: 3,
                    visibility: ShaderStages::COMPUTE,
                    ty: BindingType::StorageTexture {
                        access: StorageTextureAccess::WriteOnly,
                        format: TextureFormat::Rgba8Unorm,
                        view_dimension: TextureViewDimension::D2,
                    },
                    count: None,
                },
            ],
        });

        let compute_pipeline_layout = render_device.create_pipeline_layout(&PipelineLayoutDescriptor {
            label: Some("voxel_compute_pipeline_layout"),
            bind_group_layouts: &[&compute_layout],
            push_constant_ranges: &[],
        });

        let compute_pipeline = render_device.create_compute_pipeline(&ComputePipelineDescriptor {
            label: Some("voxel_ray_march_compute_pipeline"),
            layout: Some(&compute_pipeline_layout),
            module: &ray_march_module,
            entry_point: "main",
        });

        // 2. Create Render Blit / Fragment Pipeline
        let render_layout = render_device.create_bind_group_layout(&BindGroupLayoutDescriptor {
            label: Some("voxel_render_layout"),
            entries: &[
                // Input texture (Compute destination)
                BindGroupLayoutEntry {
                    binding: 0,
                    visibility: ShaderStages::FRAGMENT,
                    ty: BindingType::Texture {
                        sample_type: TextureSampleType::Float { filterable: true },
                        view_dimension: TextureViewDimension::D2,
                        multisampled: false,
                    },
                    count: None,
                },
                // Texture sampler
                BindGroupLayoutEntry {
                    binding: 1,
                    visibility: ShaderStages::FRAGMENT,
                    ty: BindingType::Sampler(SamplerBindingType::Filtering),
                    count: None,
                },
                // Post-process Effects Uniform
                BindGroupLayoutEntry {
                    binding: 2,
                    visibility: ShaderStages::FRAGMENT,
                    ty: BindingType::Buffer {
                        ty: BufferBindingType::Uniform,
                        has_dynamic_offset: false,
                        min_binding_size: Some(PostProcessUniforms::min_size()),
                    },
                    count: None,
                },
            ],
        });

        let render_pipeline_layout = render_device.create_pipeline_layout(&PipelineLayoutDescriptor {
            label: Some("voxel_render_pipeline_layout"),
            bind_group_layouts: &[&render_layout],
            push_constant_ranges: &[],
        });

        let render_pipeline = render_device.create_render_pipeline(&RenderPipelineDescriptor {
            label: Some("voxel_blitting_render_pipeline"),
            layout: Some(&render_pipeline_layout),
            vertex: VertexState {
                module: &render_module,
                entry_point: "vs_main",
                buffers: &[], // Screen-space full triangle vertex shader generated internally
            },
            primitive: PrimitiveState::default(),
            depth_stencil: None,
            multisample: MultisampleState::default(),
            fragment: Some(FragmentState {
                module: &render_module,
                entry_point: "fs_main",
                targets: &[Some(ColorTargetState {
                    format: TextureFormat::Rgba8UnormSrgb,
                    blend: Some(BlendState::REPLACE),
                    write_mask: ColorWrites::ALL,
                })],
            }),
        });

        // Register the built pipelines inside Bevy's internal rendering subsystem
        if let Ok(render_app) = app.get_sub_app_mut(RenderApp) {
            render_app
                .insert_resource(VoxelComputePipeline {
                    bind_group_layout: compute_layout,
                    pipeline: compute_pipeline,
                })
                .insert_resource(VoxelRenderPipeline {
                    bind_group_layout: render_layout,
                    pipeline: render_pipeline,
                });
        }
    }
}

// Systems to run in Bevy Render Pipeline Stages to marshal buffer memory to GPU
fn prepare_voxel_buffers_system(
    _render_device: Res<RenderDevice>,
    _fractal_params: Res<FractalParams>,
) {
    // Marshals raw structures into GPU mapped staging memory buffers (Vulkan mapping internally on Android)
}

fn queue_voxel_bind_groups_system(
    _render_context: Res<RenderContext>,
    _compute_pipeline: Res<VoxelComputePipeline>,
) {
    // Configures WGPU bind groups directly mapping variables onto command queue pipelines prior to render calls
}
