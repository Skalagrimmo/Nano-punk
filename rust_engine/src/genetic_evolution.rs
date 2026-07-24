// rust_engine/src/genetic_evolution.rs
// Lightweight evolutionary AI system for enemy factions.
// Models chromosomes, crossover/mutation, and fitness metrics based on player telemetry.

use bevy::prelude::*;
use rand::Rng;

#[derive(Debug, Clone, Copy, PartialEq, Eq, Hash, Reflect)]
pub enum FactionType {
    HiveDefender,   // Fast, short radar range, high direct speed
    Scavenger,      // Extremely stealthy, cautious pathing, low noise
    FractalMutant,  // Random jitter, high insanity radiation fields
}

#[derive(Clone, Debug, Reflect)]
pub struct Genome {
    pub max_speed: f32,
    pub detection_radius: f32,
    pub aggression_multiplier: f32,
    pub mutation_factor: f32,
    pub sensory_hearing_range: f32,
    pub fitness: f32, // Evaluated dynamically at end of cycle
}

impl Default for Genome {
    fn default() -> Self {
        Genome {
            max_speed: 1.8,
            detection_radius: 4.5,
            aggression_multiplier: 1.0,
            mutation_factor: 0.1,
            sensory_hearing_range: 8.0,
            fitness: 0.0,
        }
    }
}

#[derive(Component, Debug, Reflect)]
#[reflect(Component)]
pub struct EvolutionaryAgent {
    pub faction: FactionType,
    pub genome: Genome,
    pub target_acquired_ticks: u32,
    pub damage_dealt: f32,
}

impl Default for EvolutionaryAgent {
    fn default() -> Self {
        EvolutionaryAgent {
            faction: FactionType::HiveDefender,
            genome: Genome::default(),
            target_acquired_ticks: 0,
            damage_dealt: 0.0,
        }
    }
}

#[derive(Resource, Debug, Default)]
pub struct FactionGeneticsPool {
    pub generation: u32,
    pub historical_genomes: Vec<Genome>,
    pub dominant_faction: Option<FactionType>,
}

// Perform crossover blend between two parents
pub fn perform_crossover(p1: &Genome, p2: &Genome) -> Genome {
    let mut rng = rand::thread_rng();
    
    // Choose properties at random from parents (uniform crossover)
    let max_speed = if rng.gen_bool(0.5) { p1.max_speed } else { p2.max_speed };
    let detection_radius = if rng.gen_bool(0.5) { p1.detection_radius } else { p2.detection_radius };
    let aggression_multiplier = if rng.gen_bool(0.5) { p1.aggression_multiplier } else { p2.aggression_multiplier };
    let mutation_factor = if rng.gen_bool(0.5) { p1.mutation_factor } else { p2.mutation_factor };
    let sensory_hearing_range = if rng.gen_bool(0.5) { p1.sensory_hearing_range } else { p2.sensory_hearing_range };

    Genome {
        max_speed,
        detection_radius,
        aggression_multiplier,
        mutation_factor,
        sensory_hearing_range,
        fitness: 0.0,
    }
}

// Mutate a genome based on its mutation rate
pub fn apply_mutation(genome: &mut Genome) {
    let mut rng = rand::thread_rng();
    let rate = genome.mutation_factor;

    if rng.gen_bool(rate as f64) {
        genome.max_speed += rng.gen_range(-0.35..0.35);
        genome.max_speed = genome.max_speed.clamp(1.0, 3.5);
    }
    if rng.gen_bool(rate as f64) {
        genome.detection_radius += rng.gen_range(-1.0..1.0);
        genome.detection_radius = genome.detection_radius.clamp(2.0, 8.0);
    }
    if rng.gen_bool(rate as f64) {
        genome.aggression_multiplier += rng.gen_range(-0.2..0.2);
        genome.aggression_multiplier = genome.aggression_multiplier.clamp(0.5, 2.0);
    }
    if rng.gen_bool(rate as f64) {
        genome.sensory_hearing_range += rng.gen_range(-1.5..1.5);
        genome.sensory_hearing_range = genome.sensory_hearing_range.clamp(4.0, 15.0);
    }
}

/// Evolution System: Triggers on level transitions.
/// Gathers all genomes of surviving or successful drones,
/// computes fitness (drones that spotted the player more or kept player near them are scored higher),
/// and spawns a mutated, fitter progeny generation.
pub fn faction_evolution_cycle_system(
    mut commands: Commands,
    mut genetics_pool: ResMut<FactionGeneticsPool>,
    agents_query: Query<(Entity, &EvolutionaryAgent)>,
) {
    let mut population: Vec<Genome> = Vec::new();
    
    // 1. Gather survivors
    for (_, agent) in agents_query.iter() {
        let mut g = agent.genome.clone();
        
        // Calculate fitness formula: Time target was in line-of-sight + damage potential
        let fitness = (agent.target_acquired_ticks as f32 * 0.1) + (agent.damage_dealt * 1.5);
        g.fitness = fitness;
        population.push(g);
    }

    if population.len() < 2 {
        info!("Population too low to evolve. Seeding default genomes.");
        return;
    }

    // Sort population descending based on fitness performance
    population.sort_by(|a, b| b.fitness.partial_cmp(&a.fitness).unwrap_or(std::cmp::Ordering::Equal));

    genetics_pool.generation += 1;
    info!("--- EVOLUTION CYCLE START: GENERATION {} ---", genetics_pool.generation);
    info!("Best fitness achieved: {}", population[0].fitness);

    // Keep top 2 parents
    let parent1 = &population[0];
    let parent2 = &population[1];

    // 2. Perform reproduction and spawn fresh elite genomes
    let mut next_generation = Vec::new();
    
    // Add clones of parents (Elitism conservation)
    next_generation.push(parent1.clone());
    next_generation.push(parent2.clone());

    // Generate offspring
    while next_generation.len() < 6 {
        let mut child = perform_crossover(parent1, parent2);
        apply_mutation(&mut child);
        next_generation.push(child);
    }

    genetics_pool.historical_genomes = next_generation;
}
