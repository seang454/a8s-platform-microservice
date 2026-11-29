package co.istad.git.message.publisher;

import co.istad.a8scommonevents.A8sEvent;
import co.istad.a8scommonevents.A8sKafkaTopics;
import co.istad.git.domain.aggregate.GitIntegrationAggregate;
import co.istad.git.service.port.output.GitEventPublisherPort;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class GitEventKafkaPublisher implements GitEventPublisherPort {

    private final KafkaTemplate<String, Object> kafkaTemplate;

    @Override
    public void publishGitLinked(GitIntegrationAggregate git) {
        A8sEvent<GitIntegrationAggregate> event = new A8sEvent<>("GIT_REPO_LINKED", git.getId(), git);
        log.info("Publishing GIT_REPO_LINKED event for repo ID: {}", git.getId());
        kafkaTemplate.send(A8sKafkaTopics.GIT_EVENTS, git.getId().toString(), event);
    }
}
