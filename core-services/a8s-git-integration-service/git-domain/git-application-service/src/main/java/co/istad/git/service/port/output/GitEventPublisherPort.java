package co.istad.git.service.port.output;

import co.istad.git.domain.aggregate.GitIntegrationAggregate;

public interface GitEventPublisherPort {
    void publishGitLinked(GitIntegrationAggregate git);
}
