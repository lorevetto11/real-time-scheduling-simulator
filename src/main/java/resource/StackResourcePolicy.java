package resource;

import java.time.Duration;
import java.util.ArrayDeque;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

import taskSet.Chunk;
import taskSet.Task;
import taskSet.TaskSet;
import utils.Utils;
import utils.logger.MyLogger;

/**
 * The {@code StackResourcePolicy} class implements the Stack Resource Policy (SRP) by Baker
 * (Buttazzo, Hard Real-Time Computing Systems, par. 7.8). It can be used with fixed and dynamic priorities.
 * <p>
 * Each task has a static preemption level, inversely proportional to its relative deadline, and each resource
 * has a static ceiling, equal to the highest preemption level among the tasks that use it. The system ceiling is the
 * highest ceiling among the busy resources, that are kept on a stack. A job can start only if its preemption level is
 * higher than the system ceiling: once started, it never blocks on a resource.
 * <p>
 * As for the priorities, a lower number means a higher preemption level.
 */
public final class StackResourcePolicy extends ResourcesProtocol {

    private Map<Task, Integer> preemptionLevel = new HashMap<>();
    private Map<Resource, Integer> ceiling = new HashMap<>();
    private Deque<Resource> busyResources = new ArrayDeque<>();
    private List<Task> blockedTasks = new LinkedList<>();

    // GETTER AND SETTER
    public int getPreemptionLevel(Task task) {
        return this.preemptionLevel.get(task);
    }

    public int getCeiling(Resource resource) {
        return this.ceiling.get(resource);
    }

    /**
     * @return the system ceiling, or {@code Integer.MAX_VALUE} if no resource is busy
     */
    public int getSystemCeiling() {
        return this.ceilingResource()
            .map(this.ceiling::get)
            .orElse(Integer.MAX_VALUE);
    }

    // METHOD
    @Override
    public boolean canStart(Task task) {
        if (this.getPreemptionLevel(task) < this.getSystemCeiling()) {
            this.blockedTasks.remove(task);
            return true;
        }
        if (!this.blockedTasks.contains(task)) {
            this.blockedTasks.add(task);
            MyLogger.log("<" + Utils.printCurrentTime() + ", " + task.getChunks().get(0).toString()
                + " blockedOn [" + this.ceilingResource().get().toString() + "]>");
        }
        return false;
    }

    @Override
    public void access(Chunk chunk) {}

    @Override
    public void progress(Chunk chunk) {
        Task parentTask = chunk.getParent();
        boolean newLock = false;
        for (Resource resource : chunk.getResources()) {
            if (!parentTask.hasAquiredThatResource(resource)) {
                parentTask.acquireResources(List.of(resource));
                this.busyResources.push(resource);
                newLock = true;
            }
        }
        if (newLock)
            MyLogger.log("<" + Utils.printCurrentTime() + ", " + chunk.toString() + " lock " + resourcesId(chunk) + ">");
    }

    @Override
    public void release(Chunk chunk) {
        if (!chunk.hasResources())
            return;
        Task parentTask = chunk.getParent();
        for (Resource resource : chunk.getResources()) {
            parentTask.releaseResource(resource);
            this.busyResources.remove(resource);
        }
        MyLogger.log("<" + Utils.printCurrentTime() + ", " + chunk.toString() + " unlock " + resourcesId(chunk) + ">");
    }

    @Override
    public void initStructures(TaskSet taskSet) {
        this.preemptionLevel = new HashMap<>();
        this.ceiling = new HashMap<>();
        this.busyResources = new ArrayDeque<>();
        this.blockedTasks = new LinkedList<>();
        List<Duration> deadlines = taskSet.getTasks().stream()
            .map(Task::getDeadline)
            .distinct()
            .sorted()
            .collect(Collectors.toList());
        for (Task task : taskSet.getTasks()) {
            int level = deadlines.indexOf(task.getDeadline()) + 1;
            this.preemptionLevel.put(task, level);
            for (Chunk chunk : task.getChunks())
                for (Resource resource : chunk.getResources())
                    this.ceiling.merge(resource, level, Math::min);
        }
    }

    // HELPER
    /**
     * @return the busy resource with the highest ceiling, that determines the system ceiling
     */
    private Optional<Resource> ceilingResource() {
        return this.busyResources.stream()
            .min(Comparator.comparingInt(this.ceiling::get));
    }

    private static String resourcesId(Chunk chunk) {
        return chunk.getResources().stream()
            .map(Resource::toString)
            .collect(Collectors.joining(", ", "[", "]"));
    }

}
