package ch.admin.bit.jeap.reaction.observer.configuration;

import org.springframework.context.annotation.Conditional;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Matches if the instance reports by the given transport, as {@link ReactionObserverProperties#reportingTransport}
 * determines it: the transport configured in jeap.reaction.observer.reporting.transport, or the one that follows
 * the service if none is configured. The reporter of a transport carries this condition, so that an instance has
 * one reporter at most and all parts of the library agree on the transport.
 * <p>
 * Evaluated after {@link ConditionalOnReactionObserverEnabled}: a switched-off Reaction Observer does not read the
 * transport.
 */
@Target({ElementType.TYPE, ElementType.METHOD})
@Retention(RetentionPolicy.RUNTIME)
@Documented
@Conditional(OnReportingTransportCondition.class)
public @interface ConditionalOnReportingTransport {

    ReportingTransport value();
}
