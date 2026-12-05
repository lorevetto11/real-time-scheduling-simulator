package resource;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import java.math.BigDecimal;
import java.util.List;
import java.util.Set;

import org.junit.Test;

import scheduler.RMScheduler;
import taskSet.Chunk;
import taskSet.Task;
import taskSet.TaskSet;
import utils.sampler.ConstantSampler;

public class PriorityCeilingProtocolFaultAquireResourceTest {

    @Test
    public void contructor() {
        assertThatThrownBy(() -> new PriorityCeilingProtocolFaultAquireResource(4.2))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("La soglia con cui acquisire un semaforo deve essere compresa tra 0.0 e 1.0.");
    }

    @Test
    public void alwaysFaultOK() {
        Resource res1 = new Resource();
        Task task1 = new Task(
            10,
            10,
            List.of(
                new Chunk(1, new ConstantSampler(new BigDecimal(1)), List.of(res1))));
        Task task2 = new Task(
            20,
            20,
            List.of(
                new Chunk(1, new ConstantSampler(new BigDecimal(3)), List.of(res1))));
        TaskSet taskSet = new TaskSet(Set.of(task1, task2));
        ResourcesProtocol protocol = new PriorityCeilingProtocolFaultAquireResource(1.0);
        RMScheduler scheduler = new RMScheduler(taskSet, protocol, 20);
        assertThatCode(() -> scheduler.schedule())
            .doesNotThrowAnyException();
    }

}