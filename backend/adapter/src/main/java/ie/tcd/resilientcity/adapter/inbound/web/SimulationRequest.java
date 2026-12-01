package ie.tcd.resilientcity.adapter.inbound.web;

public record SimulationRequest(long seed, int steps, int vehicleCount) {
}
