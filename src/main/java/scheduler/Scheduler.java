package scheduler;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.Comparator;
import java.util.LinkedList;
import java.util.List;
import java.util.TreeSet;
import java.util.stream.Collectors;

import exeptions.DeadlineMissedException;
import resource.NoResourceProtocol;
import resource.ResourcesProtocol;
import taskSet.Task;
import taskSet.TaskSet;
import utils.MyClock;
import utils.Utils;
import utils.logger.MyLogger;
import utils.sampler.ConstantSampler;
import utils.sampler.SampleDuration;

public abstract class Scheduler {

    private final TaskSet taskSet;
    private final ResourcesProtocol resProtocol;

    private TreeSet<Task> readyTasks;
    private List<Task> blockedTask = new LinkedList<>();
    private Task lastTaskExecuted;
    private final Duration simulationDuration;

    // CONSTRUCTOR
    public Scheduler(TaskSet taskSet, double simulationDuration) {
        this(taskSet, new NoResourceProtocol(), simulationDuration);
    }

    public Scheduler(TaskSet taskSet, ResourcesProtocol resProtocol, double simulationDuration) {
        this.taskSet = taskSet;
        this.resProtocol = resProtocol;
        this.simulationDuration = SampleDuration.sample(new ConstantSampler(new BigDecimal(simulationDuration)));
        this.assignPriority();
        this.resProtocol.initStructures(this.taskSet);
        this.resProtocol.setScheduler(this);
    }

    // GETTER AND SETTER
    public ResourcesProtocol getResProtocol() {
        return this.resProtocol;
    }

    public void blockTask(Task task) {
        this.blockedTask.add(task);
    }

    public void unblockTask(Task task) {
        this.blockedTask.remove(task);
    }

    public TaskSet getTaskSet() {
        return this.taskSet;
    }

    public void updateDinamicPriority(Task task, int dinamicPriority) {
        boolean isReady = this.readyTasks.remove(task);
        task.setDinamicPriority(dinamicPriority);
        if (isReady)
            this.readyTasks.add(task);
    }

    protected TreeSet<Task> getReadyTasks() {
        return this.readyTasks;
    }

    protected void setReadyTasks(TreeSet<Task> readyTasks) {
        this.readyTasks = readyTasks;
    }

    // METHOD
    public final void schedule() throws DeadlineMissedException {
        this.reset();
        List<Duration> events = initStructures();
        this.releaseAllTasks();
        while (!events.isEmpty()) {
            Duration nextEvent = events.removeFirst();
            Duration availableTime = nextEvent.minus(MyClock.getInstance().getCurrentTime());
            this.executeFor(availableTime);
            MyClock.getInstance().advanceTo(nextEvent);
            this.checkDeadlines();
            this.relasePeriodTasks();
        }
        MyLogger.log("<" + Utils.printCurrentTime() + ", end>\n");
    }

    public final void scheduleDataset(int trace) {
        for (int i=0; i<trace; i++) {
            try {
                this.schedule();
            } catch (DeadlineMissedException e) {
                continue;
            }
        }
    }

    public abstract void addReadyTask(Task task);

    protected abstract void assignPriority();

    public abstract boolean checkFeasibility();

    // HELPER
    private List<Duration> initStructures() {
        this. readyTasks = new TreeSet<>(Comparator.comparingInt(Task::getDinamicPriority).thenComparingInt(Task::getId));
        this.taskSet.getTasks().forEach(this::addReadyTask);
        List<Duration> periods = this.taskSet.getTasks().stream()
            .map(Task::getPeriod)
            .collect(Collectors.toList());
        List<Duration> events = Utils.generatePeriodUpToMax(periods, this.simulationDuration);
        for (Task task : this.taskSet.getTasks())
            for (Duration deadline = task.getDeadline(); deadline.compareTo(this.simulationDuration) <= 0; deadline = deadline.plus(task.getPeriod()))
                if (!events.contains(deadline))
                    events.add(deadline);
        events.sort(Comparator.naturalOrder());
        return events;
    }

    private void releaseAllTasks() {
        for (Task task : this.readyTasks)
            MyLogger.log("<" + Utils.printCurrentTime() + ", release " + task.toString() + ">");
    }

    private void executeFor(Duration availableTime) throws DeadlineMissedException {
        while (availableTime.isPositive() && !this.readyTasks.isEmpty()) {
            Task currentTask = this.nextTask();
            if (currentTask == null)
                break;
            if (this.checkLastTaskExecuted(currentTask))
                MyLogger.log("<" + Utils.printCurrentTime() + ", preempt " + this.lastTaskExecuted.toString() + ">");
            Duration executedTime;
            try {
                executedTime = currentTask.execute(availableTime, this);
            } catch (DeadlineMissedException e) {
                MyLogger.log("<" + Utils.printCurrentTime() + ", deadlineMiss " + currentTask.toString() + ">\n");
                throw new DeadlineMissedException(e.getMessage());
            }
            if (executedTime.isPositive())
                this.lastTaskExecuted = currentTask;
            availableTime = availableTime.minus(executedTime);
            if (!currentTask.getIsExecuted() && !this.blockedTask.contains(currentTask))
                this.addReadyTask(currentTask);
        }
    }

    /**
     * Chooses the task to execute and removes it from the ready tasks.
     * <p>
     * The task with the highest priority is chosen if it has already started or if the protocol allows it to start.
     * Otherwise it is blocked by the protocol (SRP) and the started task with the highest priority goes on.
     *
     * @return the task to execute, or null if no task can execute
     */
    private Task nextTask() {
        Task task = this.readyTasks.first();
        if (!task.getIsStarted() && !this.resProtocol.canStart(task))
            task = this.readyTasks.stream()
                .filter(Task::getIsStarted)
                .findFirst()
                .orElse(null);
        if (task != null)
            this.readyTasks.remove(task);
        return task;
    }

    private boolean checkLastTaskExecuted(Task currentTask) {
        return !(this.lastTaskExecuted==null)
                && !this.lastTaskExecuted.equals(currentTask)
                && !this.lastTaskExecuted.getIsExecuted();
    }

    private void checkDeadlines() throws DeadlineMissedException {
        for (Task task : this.taskSet.getTasks()) {
            if (task.isAtDeadline() && !task.getIsExecuted()) {
                MyLogger.log("<" + Utils.printCurrentTime() + ", deadlineMiss " + task.toString() + ">\n");
                throw new DeadlineMissedException("Il task " + task.getId() + " ha superato la deadline");
            }
        }
    }

    private void relasePeriodTasks() throws DeadlineMissedException {
        for (Task task : this.taskSet.getTasks()) {
            if (task.toBeRelease()) {
                try {
                    task.relasePeriodTask();
                } catch (DeadlineMissedException e) {
                    MyLogger.log("<" + Utils.printCurrentTime() + ", deadlineMiss " + task.toString() + ">\n");
                    throw new DeadlineMissedException(e.getMessage());
                }
                this.addReadyTask(task);
            }
        }
    }

    private void reset() {
        MyClock.reset();
        this.taskSet.reset();
        this.assignPriority();
        this.resProtocol.initStructures(this.taskSet);
        this.resProtocol.setScheduler(this);
    }

}