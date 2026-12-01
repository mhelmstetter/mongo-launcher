package com.mongodb.launcher.atlas;

import com.mongodb.atlas.api.clients.AtlasApiBase;
import com.mongodb.atlas.api.clients.AtlasClustersClient;
import com.mongodb.launcher.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Map;

public class AtlasClusterLauncher implements ClusterLauncher<AtlasClusterSpec> {
    
    private static final Logger logger = LoggerFactory.getLogger(AtlasClusterLauncher.class);
    
    @Override
    public ClusterInstance launch(AtlasClusterSpec spec) throws ClusterLaunchException {
        logger.info("Launching Atlas cluster: {}", spec.getName());
        
        try {
            // Validate required fields
            if (spec.getApiPublicKey() == null || spec.getApiPrivateKey() == null) {
                throw new ClusterLaunchException("Atlas API credentials are required");
            }
            if (spec.getProjectId() == null) {
                throw new ClusterLaunchException("Atlas project ID is required");
            }
            
            // Initialize Atlas API client
            AtlasApiBase apiBase = new AtlasApiBase(spec.getApiPublicKey(), spec.getApiPrivateKey());
            AtlasClustersClient clustersClient = new AtlasClustersClient(apiBase);
            
            // Create the cluster
            logger.info("Creating Atlas cluster '{}' in project {}", spec.getName(), spec.getProjectId());
            Map<String, Object> clusterResponse = clustersClient.createCluster(
                spec.getProjectId(),
                spec.getName(),
                spec.getInstanceSize(),
                spec.getMongoVersion(),
                spec.getRegion(),
                spec.getCloudProvider()
            );
            
            String clusterId = (String) clusterResponse.get("id");
            ClusterInstance instance = new ClusterInstance(
                clusterId != null ? clusterId : generateClusterId(spec),
                spec.getName(),
                spec
            );
            
            // Set initial status
            String stateName = (String) clusterResponse.get("stateName");
            if ("CREATING".equals(stateName)) {
                instance.setStatus(ClusterInstance.Status.STARTING);
            } else if ("IDLE".equals(stateName)) {
                instance.setStatus(ClusterInstance.Status.READY);
            } else {
                instance.setStatus(ClusterInstance.Status.CREATING);
            }
            
            // Wait for cluster to be ready if requested
            if (spec.isWaitForReady() && !"IDLE".equals(stateName)) {
                logger.info("Waiting for cluster '{}' to be ready...", spec.getName());
                boolean isReady = clustersClient.waitForClusterState(
                    spec.getProjectId(),
                    spec.getName(),
                    "IDLE",
                    900 // 15 minute timeout
                );
                
                if (!isReady) {
                    logger.warn("Timeout waiting for cluster '{}' to be ready", spec.getName());
                    instance.setStatus(ClusterInstance.Status.ERROR);
                } else {
                    instance.setStatus(ClusterInstance.Status.READY);
                }
            }
            
            // Get final cluster details including connection string
            if (instance.getStatus() == ClusterInstance.Status.READY) {
                try {
                    Map<String, Object> finalCluster = clustersClient.getCluster(
                        spec.getProjectId(),
                        spec.getName()
                    );
                    String connectionString = extractConnectionString(finalCluster);
                    instance.setConnectionString(connectionString);
                } catch (Exception e) {
                    logger.warn("Failed to retrieve connection string: {}", e.getMessage());
                    instance.setConnectionString(generateConnectionString(spec));
                }
            } else {
                instance.setConnectionString(generateConnectionString(spec));
            }
            
            logger.info("Atlas cluster {} launched with status: {}", spec.getName(), instance.getStatus());
            return instance;
            
        } catch (Exception e) {
            logger.error("Failed to launch Atlas cluster '{}': {}", spec.getName(), e.getMessage());
            throw new ClusterLaunchException("Failed to launch Atlas cluster: " + spec.getName(), e);
        }
    }
    
    @Override
    public void stop(ClusterInstance instance) throws ClusterLaunchException {
        logger.info("Stopping Atlas cluster: {}", instance.getName());
        instance.setStatus(ClusterInstance.Status.STOPPED);
    }
    
    @Override
    public void destroy(ClusterInstance instance) throws ClusterLaunchException {
        logger.info("Destroying Atlas cluster: {}", instance.getName());
        instance.setStatus(ClusterInstance.Status.DESTROYED);
    }
    
    @Override
    public ClusterInstance.Status getStatus(ClusterInstance instance) throws ClusterLaunchException {
        AtlasClusterSpec spec = (AtlasClusterSpec) instance.getSpec();
        
        try {
            if (spec.getApiPublicKey() == null || spec.getApiPrivateKey() == null || spec.getProjectId() == null) {
                return instance.getStatus(); // Fall back to cached status if API credentials not available
            }
            
            AtlasApiBase apiBase = new AtlasApiBase(spec.getApiPublicKey(), spec.getApiPrivateKey());
            AtlasClustersClient clustersClient = new AtlasClustersClient(apiBase);
            
            Map<String, Object> cluster = clustersClient.getCluster(spec.getProjectId(), instance.getName());
            String stateName = (String) cluster.get("stateName");
            
            ClusterInstance.Status status = mapAtlasStateToStatus(stateName);
            instance.setStatus(status); // Update cached status
            return status;
            
        } catch (Exception e) {
            logger.warn("Failed to get Atlas cluster status for '{}': {}", instance.getName(), e.getMessage());
            return instance.getStatus(); // Fall back to cached status
        }
    }
    
    private ClusterInstance.Status mapAtlasStateToStatus(String atlasState) {
        if (atlasState == null) {
            return ClusterInstance.Status.CREATING;
        }
        
        switch (atlasState.toUpperCase()) {
            case "IDLE":
                return ClusterInstance.Status.READY;
            case "CREATING":
            case "UPDATING":
                return ClusterInstance.Status.STARTING;
            case "DELETING":
                return ClusterInstance.Status.STOPPING;
            case "DELETED":
                return ClusterInstance.Status.DESTROYED;
            default:
                return ClusterInstance.Status.CREATING;
        }
    }
    
    @Override
    public boolean supports(ClusterSpec spec) {
        return spec instanceof AtlasClusterSpec;
    }
    
    private String generateClusterId(AtlasClusterSpec spec) {
        return "atlas-" + spec.getName() + "-" + System.currentTimeMillis();
    }
    
    private String extractConnectionString(Map<String, Object> cluster) {
        Map<String, Object> connectionStrings = (Map<String, Object>) cluster.get("connectionStrings");
        if (connectionStrings != null) {
            String standardSrv = (String) connectionStrings.get("standardSrv");
            if (standardSrv != null) {
                return standardSrv;
            }
        }
        return generateConnectionString((String) cluster.get("name"));
    }
    
    private String generateConnectionString(AtlasClusterSpec spec) {
        return generateConnectionString(spec.getName());
    }
    
    private String generateConnectionString(String clusterName) {
        return "mongodb+srv://" + clusterName + ".mongodb.net/";
    }
}