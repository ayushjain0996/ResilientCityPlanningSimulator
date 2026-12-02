package ie.tcd.resilientcity.adapter.outbound.simulation;

/** The JSON body of {@code POST /simulate} on the Simulation Engine. */
record EngineSimulationRequest(long seed, int steps, int vehicleCount) {
}
