# Multi-UAV Edge Offloading Simulation (CloudSim Plus)

This project simulates energy-efficient task offloading in a multi-UAV edge computing environment using **CloudSim Plus v4.3.1**. It compares the performance between UAV edge nodes and a fallback cloud data center using a custom offloading strategy.

## Requirements

- Java 1.8  
- Eclipse IDE 2020-12  
- Maven  
- CloudSim Plus version 4.3.1

## How to Set Up the Project

1. Open **Eclipse**.

2. Go to:  
   `File → Import → Maven → Existing Maven Project`

3. Select the root folder of the project and click **Finish**.  

## How to Run the Simulation

1. In Eclipse, open the following package:  
   `org.cloudsimplus.uavsim`

2. Inside that package, locate the file:  
   `UAVEdgeSimulation.java`

3. Right-click on the file →  
   `Run As → Java Application`

4. The simulation will start in the Eclipse console, showing results like latency, energy usage, and task assignments.

## Notes

- The project is based on a simplified architecture from the research paper:  
  **"Energy-Efficient Computation Offloading in Edge Computing for Multi-UAV Networks"**

- You can edit `UAVEdgeSimulation.java` to adjust the number of UAVs, cloud VMs, or time slots.


