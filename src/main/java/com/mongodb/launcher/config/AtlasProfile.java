package com.mongodb.launcher.config;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.ArrayList;
import java.util.List;

/**
 * Represents an Atlas profile containing API credentials and associated project information.
 * Supports multiple profiles for different Atlas organizations or accounts.
 */
public class AtlasProfile {
    
    @JsonProperty("name")
    private String name;
    
    @JsonProperty("apiPublicKey")
    private String apiPublicKey;
    
    @JsonProperty("apiPrivateKey")
    private String apiPrivateKey;
    
    @JsonProperty("defaultProjectId")
    private String defaultProjectId;
    
    @JsonProperty("defaultProjectName")
    private String defaultProjectName;
    
    @JsonProperty("recentProjects")
    private List<AtlasProject> recentProjects = new ArrayList<>();
    
    @JsonProperty("defaultCloudProvider")
    private String defaultCloudProvider = "AWS";
    
    @JsonProperty("defaultRegion")
    private String defaultRegion = "US_EAST_1";
    
    @JsonProperty("defaultInstanceSize")
    private String defaultInstanceSize = "M10";
    
    public AtlasProfile() {}
    
    public AtlasProfile(String name, String apiPublicKey, String apiPrivateKey) {
        this.name = name;
        this.apiPublicKey = apiPublicKey;
        this.apiPrivateKey = apiPrivateKey;
    }
    
    public String getName() {
        return name;
    }
    
    public void setName(String name) {
        this.name = name;
    }
    
    public String getApiPublicKey() {
        return apiPublicKey;
    }
    
    public void setApiPublicKey(String apiPublicKey) {
        this.apiPublicKey = apiPublicKey;
    }
    
    public String getApiPrivateKey() {
        return apiPrivateKey;
    }
    
    public void setApiPrivateKey(String apiPrivateKey) {
        this.apiPrivateKey = apiPrivateKey;
    }
    
    public String getDefaultProjectId() {
        return defaultProjectId;
    }
    
    public void setDefaultProjectId(String defaultProjectId) {
        this.defaultProjectId = defaultProjectId;
    }
    
    public String getDefaultProjectName() {
        return defaultProjectName;
    }
    
    public void setDefaultProjectName(String defaultProjectName) {
        this.defaultProjectName = defaultProjectName;
    }
    
    public List<AtlasProject> getRecentProjects() {
        if (recentProjects == null) {
            recentProjects = new ArrayList<>();
        }
        return recentProjects;
    }
    
    public void setRecentProjects(List<AtlasProject> recentProjects) {
        this.recentProjects = recentProjects;
    }
    
    public void addRecentProject(String projectId, String projectName) {
        if (recentProjects == null) {
            recentProjects = new ArrayList<>();
        }
        
        // Remove if already exists
        recentProjects.removeIf(p -> projectId.equals(p.getId()));
        
        // Add to front
        recentProjects.add(0, new AtlasProject(projectId, projectName));
        
        // Keep only last 10
        if (recentProjects.size() > 10) {
            recentProjects = recentProjects.subList(0, 10);
        }
    }
    
    public String getDefaultCloudProvider() {
        return defaultCloudProvider;
    }
    
    public void setDefaultCloudProvider(String defaultCloudProvider) {
        this.defaultCloudProvider = defaultCloudProvider;
    }
    
    public String getDefaultRegion() {
        return defaultRegion;
    }
    
    public void setDefaultRegion(String defaultRegion) {
        this.defaultRegion = defaultRegion;
    }
    
    public String getDefaultInstanceSize() {
        return defaultInstanceSize;
    }
    
    public void setDefaultInstanceSize(String defaultInstanceSize) {
        this.defaultInstanceSize = defaultInstanceSize;
    }
    
    public boolean hasValidCredentials() {
        return apiPublicKey != null && !apiPublicKey.trim().isEmpty() &&
               apiPrivateKey != null && !apiPrivateKey.trim().isEmpty();
    }
    
    /**
     * Represents an Atlas project with ID and name
     */
    public static class AtlasProject {
        @JsonProperty("id")
        private String id;
        
        @JsonProperty("name")
        private String name;
        
        public AtlasProject() {}
        
        public AtlasProject(String id, String name) {
            this.id = id;
            this.name = name;
        }
        
        public String getId() {
            return id;
        }
        
        public void setId(String id) {
            this.id = id;
        }
        
        public String getName() {
            return name;
        }
        
        public void setName(String name) {
            this.name = name;
        }
        
        @Override
        public String toString() {
            return name + " (" + id + ")";
        }
    }
}