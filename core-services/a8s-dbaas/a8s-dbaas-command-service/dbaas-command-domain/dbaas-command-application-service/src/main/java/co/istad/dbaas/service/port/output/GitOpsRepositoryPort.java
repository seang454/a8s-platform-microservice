package co.istad.dbaas.service.port.output;

/**
 * Output Port for committing and deleting GitOps manifests/values in the external Git repository.
 */
public interface GitOpsRepositoryPort {

    String commitFile(String filePath, String content, String commitMessage);

    void deleteFile(String filePath, String commitMessage);

    String getRepoUrl();

    String getDefaultRevision();

    String getBlueprintsRepoUrl();

    String getHaDbChartPath();
}
