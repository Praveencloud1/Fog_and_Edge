package uavsim;

import org.cloudbus.cloudsim.brokers.DatacenterBrokerSimple;
import org.cloudbus.cloudsim.core.CloudSim;
import org.cloudbus.cloudsim.vms.Vm;
import org.cloudbus.cloudsim.cloudlets.Cloudlet;

import java.util.*;

public class TacticalBrokerECOP extends DatacenterBrokerSimple {

    private final Map<Long, String> localVmIdentityMap;
    private final Map<Long, Integer> knownTaskSlots;
    private final Set<Long> busyNodes = new HashSet<>();
    private final Random customFluctuation = new Random();
    private int currentSimSlot = 0;

    public TacticalBrokerECOP(CloudSim simulation, Map<Long, String> vmTags, Map<Long, Integer> taskSlotMap) {
        super(simulation);
        this.localVmIdentityMap = vmTags;
        this.knownTaskSlots = taskSlotMap;
    }

    public void updateSlotCounter(int slot) {
        this.currentSimSlot = slot;
    }

    protected void scheduleTasksToVms() {
        for (Cloudlet eachTask : getCloudletSubmittedList()) {
            Vm assignedEdge = pickUavEdge(eachTask);
            if (assignedEdge != null) {
                bindCloudletToVm(eachTask, assignedEdge);
                busyNodes.add(assignedEdge.getId());
            } else {
                Vm fallbackCloud = pickAnyCloudVm();
                if (fallbackCloud != null) {
                    bindCloudletToVm(eachTask, fallbackCloud);
                }
            }
        }
    }

    private Vm pickUavEdge(Cloudlet task) {
        Vm bestChoice = null;
        double bestScore = Double.NEGATIVE_INFINITY;

        for (Vm node : getVmCreatedList()) {
            if (!"UAV".equals(localVmIdentityMap.getOrDefault(node.getId(), ""))) continue;
            if (busyNodes.contains(node.getId())) continue;
            if (!isNodeVisibleForThisTask(node, task)) continue;

            double score = getFakeEfficiencyScore(node, task);
            if (score > bestScore) {
                bestScore = score;
                bestChoice = node;
            }
        }
        return bestChoice;
    }

    private Vm pickAnyCloudVm() {
        for (Vm node : getVmCreatedList()) {
            if ("Cloud".equals(localVmIdentityMap.getOrDefault(node.getId(), "")) && !busyNodes.contains(node.getId())) {
                return node;
            }
        }
        return null;
    }

    private boolean isNodeVisibleForThisTask(Vm vm, Cloudlet task) {
        int slot = knownTaskSlots.getOrDefault(task.getId(), 0); 
        return (vm.getId() + task.getId() + slot) % 4 != 0;
    }

    private double getFakeEfficiencyScore(Vm vm, Cloudlet task) {
        double fakeLoad = 0.4 + (customFluctuation.nextDouble() * 0.5);
        double urgency = task.getLength() / 10000.0;
        return urgency - fakeLoad;
    }
}
