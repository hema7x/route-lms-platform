package com.route.lms.common;

import com.route.lms.common.logging.SlowServiceAspect;
import com.route.lms.course.service.CourseService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mockito;
import org.springframework.aop.aspectj.annotation.AspectJProxyFactory;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(OutputCaptureExtension.class)
class SlowServiceAspectTests {

    private final CourseService target = Mockito.mock(CourseService.class);
    private final CourseService service = proxy();

    @Test
    void logsTheNameAndDurationOfASlowMethod(CapturedOutput output) {
        when(target.publish(any(), any())).thenAnswer(call -> {
            Thread.sleep(550);
            return null;
        });
        service.publish(987654L, null);
        assertThat(output).containsPattern("Slow service method CourseService\\.publish\\(\\.\\.\\) took \\d{3,} ms")
                .doesNotContain("987654");
    }

    @Test
    void logsASlowMethodThatFailsAndKeepsItsException(CapturedOutput output) {
        when(target.publish(any(), any())).thenAnswer(call -> {
            Thread.sleep(550);
            throw new IllegalStateException("boom");
        });
        assertThatThrownBy(() -> service.publish(1L, null)).isInstanceOf(IllegalStateException.class).hasMessage("boom");
        assertThat(output).contains("Slow service method CourseService.publish(..)");
    }

    @Test
    void staysSilentForAFastMethod(CapturedOutput output) {
        service.publish(1L, null);
        assertThat(output).doesNotContain("Slow service method");
    }

    private CourseService proxy() {
        AspectJProxyFactory factory = new AspectJProxyFactory(target);
        factory.setProxyTargetClass(true);
        factory.addAspect(new SlowServiceAspect());
        return factory.getProxy();
    }
}
