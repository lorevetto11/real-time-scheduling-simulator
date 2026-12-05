package resource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import java.math.BigDecimal;
import java.util.List;
import java.util.Set;

import org.junit.Test;
import org.oristool.simulator.samplers.Sampler;

import helper.ReflectionUtils;
import scheduler.RMScheduler;
import taskSet.Chunk;
import taskSet.Task;
import taskSet.TaskSet;
import utils.sampler.ConstantSampler;

public class PriorityCeilingProtocolFaultSetPriorityTest {

    @Test
    public void constructor() {
        PriorityCeilingProtocolFaultSetPriority faultInstance = new PriorityCeilingProtocolFaultSetPriority(-2, 3);
        Sampler delta = (Sampler) ReflectionUtils.getField(faultInstance, "delta");
        assertThat(delta.getSample().intValue())
            .isInstanceOf(Integer.class)
            .isGreaterThanOrEqualTo(-1)
            .isLessThanOrEqualTo(2);
    }

    @Test
    public void samePriorityTaskNotLostOK() {
        Resource res1 = new Resource();
        Task task1 = new Task(
            10,
            10,
            List.of(
                new Chunk(1, new ConstantSampler(new BigDecimal(2)))));
        Task task2 = new Task(
            40,
            40,
            List.of(
                new Chunk(1, new ConstantSampler(new BigDecimal(10)), List.of(res1))));
        Task task3 = new Task(
            80,
            80,
            List.of(
                new Chunk(1, new ConstantSampler(new BigDecimal(5)))));
        TaskSet taskSet = new TaskSet(Set.of(task1, task2, task3));
        ResourcesProtocol protocol = new PriorityCeilingProtocolFaultSetPriority(1, 1);
        RMScheduler scheduler = new RMScheduler(taskSet, protocol, 80);
        assertThatCode(() -> scheduler.schedule())
            .doesNotThrowAnyException();
    }

}