package uavsim;

import org.cloudbus.cloudsim.brokers.DatacenterBrokerSimple;
import org.cloudbus.cloudsim.cloudlets.Cloudlet;
import org.cloudbus.cloudsim.cloudlets.CloudletSimple;
import org.cloudbus.cloudsim.core.CloudSim;
import org.cloudbus.cloudsim.datacenters.Datacenter;
import org.cloudbus.cloudsim.datacenters.DatacenterSimple;
import org.cloudbus.cloudsim.hosts.Host;
import org.cloudbus.cloudsim.hosts.HostSimple;
import org.cloudbus.cloudsim.provisioners.PeProvisionerSimple;
import org.cloudbus.cloudsim.resources.Pe;
import org.cloudbus.cloudsim.resources.PeSimple;
import org.cloudbus.cloudsim.schedulers.vm.VmSchedulerTimeShared;
import org.cloudbus.cloudsim.utilizationmodels.UtilizationModelDynamic;
import org.cloudbus.cloudsim.vms.Vm;
import org.cloudbus.cloudsim.vms.VmSimple;

import java.util.*;

public class UAVEdgeSimulation {

    private static final int MIPS = 1000;
    private static final long STORAGE = 10000; 
    private static final long BANDWIDTH = 1000; 
    private static final int RAM = 2048; 

    private CloudSim cloudSim;
    private DatacenterBrokerSimple missionPlanner;
    private Datacenter edgeZone;
    private Datacenter cloudZone;

    private Map<Long, String> vmTag = new HashMap<>();
    private final Map<Long, Integer> taskSlotMap = new HashMap<>();



    public static void main(String[] args) {
        new UAVEdgeSimulation().start();
    }

    private void start() {
        cloudSim = new CloudSim();

        edgeZone = createZone("Edge Zone", 2);
        cloudZone = createZone("Cloud Zone", 2);

        missionPlanner = new TacticalBrokerECOP(cloudSim, vmTag, taskSlotMap);
        List<Vm> allVMs = new ArrayList<>();
        allVMs.addAll(createVMsForZone("UAV", 2, edgeZone));
        allVMs.addAll(createVMsForZone("Cloud", 2, cloudZone));

        missionPlanner.submitVmList(allVMs);

        int totalTimeSlots = 3;
        int tasksPerSlot = 4;

        for (int slot = 0; slot < totalTimeSlots; slot++) {
            if (missionPlanner instanceof TacticalBrokerECOP) {
                ((TacticalBrokerECOP) missionPlanner).updateSlotCounter(slot);
            }

            List<Cloudlet> tasksThisSlot = generateTimedTasks(tasksPerSlot, slot);
            missionPlanner.submitCloudletList(tasksThisSlot);
           
        }

        cloudSim.start();

        printResults();
    }


    private Datacenter createZone(String name, int hostCount) {
        List<Host> hosts = new ArrayList<>();

        for (int i = 0; i < hostCount; i++) {
            List<Pe> peList = new ArrayList<>();
            peList.add(new PeSimple(MIPS, new PeProvisionerSimple()));

            Host host = new HostSimple(8192, BANDWIDTH, STORAGE, peList)
                    .setVmScheduler(new VmSchedulerTimeShared());
            hosts.add(host);
        }

        return new DatacenterSimple(cloudSim, hosts);
    }

    private List<Vm> createVMsForZone(String type, int count, Datacenter zone) {
        List<Vm> vmList = new ArrayList<>();

        for (int i = 0; i < count; i++) {
            Vm vm = new VmSimple(MIPS, 1)
                    .setRam(RAM)
                    .setBw(BANDWIDTH)
                    .setSize(STORAGE);
            vmList.add(vm);
            vmTag.put(vm.getId(), type);
        }

        return vmList;
    }

    private List<Cloudlet> generateOffloadTasks(int totalTasks) {
        List<Cloudlet> tasks = new ArrayList<>();
        UtilizationModelDynamic usage = new UtilizationModelDynamic(0.7);

        for (int i = 0; i < totalTasks; i++) {
            Cloudlet task = new CloudletSimple(10000, 2, usage)
                    .setSizes(1024)
                    .setUtilizationModelBw(usage)
                    .setUtilizationModelRam(usage);
            tasks.add(task);
        }

        return tasks;
    }
    
    private List<Cloudlet> generateTimedTasks(int taskCount, int slotIndex) {
        List<Cloudlet> batch = new ArrayList<>();
        UtilizationModelDynamic usage = new UtilizationModelDynamic(0.7);

        for (int i = 0; i < taskCount; i++) {
            Cloudlet task = new CloudletSimple(8000 + (slotIndex * 1000), 2, usage)
                    .setSizes(1024)
                    .setUtilizationModelBw(usage)
                    .setUtilizationModelRam(usage);

            task.setId(1000 * slotIndex + i); 
            taskSlotMap.put(task.getId(), slotIndex);
            batch.add(task);
        }

        return batch;
    }
    private void printResults() {
        double totalUavLatency = 0.0;
        double totalCloudLatency = 0.0;
        double totalDataUav = 0.0;
        double totalDataCloud = 0.0;
        double cloudOnlyTotalLatency = 0.0;
        double cloudOnlyTotalEnergy = 0.0;

        System.out.println("\n=== UAV Task Offloading Results ===");
        System.out.printf("%-10s %-6s %-8s %-12s %-12s %-12s %-10s %-6s %-8s\n",
                "Task ID", "VM", "Type", "Start", "Finish", "Duration", "Energy", "Slot", "Latency");

        Map<Long, String> finalVmTag = new HashMap<>();
        for (Vm vm : missionPlanner.getVmCreatedList()) {
            long id = vm.getId();
            String type = (id < 2) ? "UAV" : "Cloud"; 
            finalVmTag.put(id, type);
        }

        int uavTasks = 0;
        int cloudTasks = 0;
        double uavEnergy = 0.0;
        double cloudEnergy = 0.0;

        Map<Integer, Integer> slotCounter = new HashMap<>();

        for (Cloudlet task : missionPlanner.getCloudletFinishedList()) {
            Vm assignedVm = task.getVm();
            long vmId = assignedVm.getId();
            String type = finalVmTag.getOrDefault(vmId, "Unknown");

            double duration = task.getFinishTime() - task.getExecStartTime();
            double utilization = 0.7;
            double energy = estimateEnergy(duration, utilization, type);

            int slot = taskSlotMap.getOrDefault(task.getId(), -1);
            slotCounter.put(slot, slotCounter.getOrDefault(slot, 0) + 1);

            double latency = simulateLatency(type);

            if ("UAV".equals(type)) {
                uavTasks++;
                uavEnergy += energy;
                totalUavLatency += latency;
                totalDataUav += 1.0; 
            } else {
                cloudTasks++;
                cloudEnergy += energy;
                totalCloudLatency += latency;
                totalDataCloud += 1.0; 
            }
            double cloudOnlyLatency = 80 + new Random().nextDouble() * 70;
            double cloudOnlyEnergy = 0.2 * duration * utilization;
            cloudOnlyTotalLatency += cloudOnlyLatency;
            cloudOnlyTotalEnergy += cloudOnlyEnergy;

            System.out.printf("%-10d %-6d %-8s %-12.2f %-12.2f %-12.2f %-10.2f %-6d %-8.2f\n",
                    task.getId(), vmId, type, task.getExecStartTime(), task.getFinishTime(), duration, energy, slot, latency);
        }

        System.out.println("\n=== Summary ===");
        System.out.println("Total Tasks: " + (uavTasks + cloudTasks));
        System.out.println("-> Processed by UAVs: " + uavTasks);
        System.out.println("-> Processed by Cloud: " + cloudTasks);
        System.out.printf("-> Total UAV Energy Used: %.2f units\n", uavEnergy);
        System.out.printf("-> Total Cloud Energy Used: %.2f units\n", cloudEnergy);
        System.out.printf("\n-> Avg Latency UAVs: %.2f ms\n", uavTasks > 0 ? totalUavLatency / uavTasks : 0.0);
        System.out.printf("-> Avg Latency Cloud: %.2f ms\n", cloudTasks > 0 ? totalCloudLatency / cloudTasks : 0.0);
        System.out.printf("-> Total Latency UAVs: %.2f ms\n", totalUavLatency);
        System.out.printf("-> Total Latency Cloud: %.2f ms\n", totalCloudLatency);

        System.out.println("\n=== Bandwidth / Data Transfer Impact ===");
        System.out.printf("-> Total Input Data Processed at UAVs (Edge): %.2f MB\n", totalDataUav);
        System.out.printf("-> Total Input Data Sent to Cloud: %.2f MB\n", totalDataCloud);

        System.out.println("\n=== Hypothetical Cloud-Only Comparison ===");
        System.out.printf("-> Avg Latency (Cloud-Only): %.2f ms\n", cloudOnlyTotalLatency / (uavTasks + cloudTasks));
        System.out.printf("-> Total Energy (Cloud-Only): %.2f units\n", cloudOnlyTotalEnergy);

        System.out.println("\nTasks per Time Slot:");
        for (Map.Entry<Integer, Integer> entry : slotCounter.entrySet()) {
            System.out.println("Slot " + entry.getKey() + ": " + entry.getValue() + " task(s)");
        }
    }

    private double estimateEnergy(double duration, double utilization, String type) {
        double baseRate = type.equals("UAV") ? 0.5 : 0.2;
        return baseRate * duration * utilization;
    }

    private double simulateLatency(String type) {
        if ("UAV".equals(type)) {
            return 10 + new Random().nextDouble() * 10;
        } else if ("Cloud".equals(type)) {
            return 80 + new Random().nextDouble() * 70;
        }
        return 999;
    }
}