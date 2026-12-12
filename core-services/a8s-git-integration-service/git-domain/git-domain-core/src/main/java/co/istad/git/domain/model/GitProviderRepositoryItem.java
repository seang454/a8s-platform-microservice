package co.istad.git.domain.model;

public record GitProviderRepositoryItem(
        String provider,
        String id,
        String name,
        String fullName,
        String htmlUrl,
        String cloneUrl,
        String defaultBranch,
        boolean privateRepo
) {}
