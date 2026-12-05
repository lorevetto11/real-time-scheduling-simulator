package resource;

import exeptions.AccessResourceProtocolExeption;
import scheduler.Scheduler;
import taskSet.Chunk;
import taskSet.Task;
import taskSet.TaskSet;

public abstract class ResourcesProtocol {

    private Scheduler scheduler;

    // GETTER AND SETTER
    public void setScheduler(Scheduler scheduler) {
        this.scheduler = scheduler;
    }

    protected Scheduler getScheduler() {
        return this.scheduler;
    }

    // METHOD
    public abstract void access(Chunk chunk) throws AccessResourceProtocolExeption;

    public abstract void progress(Chunk chunk);

    public abstract void release(Chunk chunk);

    public abstract void initStructures(TaskSet taskSet);

    /**
     * Checks if a job that has not started yet can start its execution.
     * Protocols that block a job only when it requests a resource (like PCP) always allow it.
     *
     * @param task the task whose job is the next one to be scheduled
     * @return true if the job can start, false otherwise
     */
    public boolean canStart(Task task) {
        return true;
    }

}