package com.mongodb.launcher.cli;

import com.mongodb.atlas.api.clients.AtlasApiBase;
import com.mongodb.atlas.api.clients.AtlasClustersClient;
import com.mongodb.launcher.config.AtlasProfile;
import com.mongodb.launcher.config.ConfigManager;
import picocli.CommandLine.Command;

import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;

@Command(
    name = "list",
    description = "List all managed clusters"
)
public class ListCommand implements Callable<Integer> {
    
    @Override
    public Integer call() throws Exception {
        System.out.println("Listing all clusters:");
        System.out.println();
        
        try {
            ConfigManager configManager = new ConfigManager();
            AtlasProfile defaultProfile = configManager.getDefaultAtlasProfile();
            
            if (defaultProfile != null) {
                System.out.println("Atlas Clusters:");
                System.out.println("===============");
                
                AtlasApiBase apiBase = new AtlasApiBase(
                    defaultProfile.getApiPublicKey(), 
                    defaultProfile.getApiPrivateKey()
                );
                AtlasClustersClient clustersClient = new AtlasClustersClient(apiBase);
                
                // Get projects and list clusters for each
                Map<String, String> projects = clustersClient.getProjects(java.util.Set.of());
                
                if (projects.isEmpty()) {
                    System.out.println("No Atlas projects found.");
                } else {
                    for (Map.Entry<String, String> project : projects.entrySet()) {
                        String projectName = project.getKey();
                        String projectId = project.getValue();
                        
                        System.out.println("\nProject: " + projectName + " (" + projectId + ")");
                        System.out.println("-".repeat(50));
                        
                        List<Map<String, Object>> clusters = clustersClient.getClusters(projectId);
                        
                        if (clusters.isEmpty()) {
                            System.out.println("  No clusters found");
                        } else {
                            for (Map<String, Object> cluster : clusters) {
                                String name = (String) cluster.get("name");
                                String stateName = (String) cluster.get("stateName");
                                String mongoVersion = (String) cluster.get("mongoDBVersion");
                                String clusterType = (String) cluster.get("clusterType");
                                
                                System.out.printf("  %-20s %-10s %-8s %s%n", 
                                    name != null ? name : "<unknown>",
                                    stateName != null ? stateName : "<unknown>",
                                    mongoVersion != null ? mongoVersion : "<unknown>",
                                    clusterType != null ? clusterType : "<unknown>");
                            }
                        }
                    }
                }
            } else {
                System.out.println("No Atlas profile configured. Use 'mongo-launcher config' to set up Atlas credentials.");
            }
            
            System.out.println();
            System.out.println("Local Clusters:");
            System.out.println("===============");
            System.out.println("Local cluster listing not yet implemented.");
            
        } catch (Exception e) {
            System.err.println("Error listing clusters: " + e.getMessage());
            return 1;
        }
        
        return 0;
    }
}