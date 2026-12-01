package com.mongodb.launcher.config;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.HashMap;
import java.util.Map;

public class UserConfig {
    
    @JsonProperty("defaultMongoVersion")
    private String defaultMongoVersion = "7.0";
    
    @JsonProperty("defaultAtlasProjectId")
    private String defaultAtlasProjectId;
    
    @JsonProperty("defaultInstanceSize")
    private String defaultInstanceSize = "M10";
    
    @JsonProperty("defaultRegion")
    private String defaultRegion = "US_EAST_1";
    
    @JsonProperty("defaultCloudProvider")
    private String defaultCloudProvider = "AWS";
    
    @JsonProperty("interactiveMode")
    private boolean interactiveMode = true;
    
    @JsonProperty("defaultDataPath")
    private String defaultDataPath;
    
    @JsonProperty("defaultLogPath")
    private String defaultLogPath;
    
    @JsonProperty("customProperties")
    private Map<String, String> customProperties = new HashMap<>();
    
    @JsonProperty("atlasProfiles")
    private Map<String, AtlasProfile> atlasProfiles = new HashMap<>();
    
    @JsonProperty("defaultAtlasProfile")
    private String defaultAtlasProfile;
    
    @JsonProperty("waitForClusterReady")
    private boolean waitForClusterReady = true;
    
    @JsonProperty("clusterTimeoutSeconds")
    private int clusterTimeoutSeconds = 900;
    
    // Legacy fields for backward compatibility - will be migrated to profiles
    @JsonProperty("apiPublicKey")
    @Deprecated
    private String apiPublicKey;
    
    @JsonProperty("apiPrivateKey")
    @Deprecated
    private String apiPrivateKey;
    
    public UserConfig() {
        // Set platform-specific defaults
        initializeDefaults();
    }
    
    private void initializeDefaults() {
        String userHome = System.getProperty("user.home");
        String osName = System.getProperty("os.name").toLowerCase();
        
        if (osName.contains("win")) {
            defaultDataPath = userHome + "\\AppData\\Local\\MongoLauncher\\data";
            defaultLogPath = userHome + "\\AppData\\Local\\MongoLauncher\\logs";
        } else {
            defaultDataPath = userHome + "/.mongo-launcher/data";
            defaultLogPath = userHome + "/.mongo-launcher/logs";
        }
    }
    
    // Getters and setters
    public String getDefaultMongoVersion() {
        return defaultMongoVersion;
    }
    
    public void setDefaultMongoVersion(String defaultMongoVersion) {
        this.defaultMongoVersion = defaultMongoVersion;
    }
    
    public String getDefaultAtlasProjectId() {
        return defaultAtlasProjectId;
    }
    
    public void setDefaultAtlasProjectId(String defaultAtlasProjectId) {
        this.defaultAtlasProjectId = defaultAtlasProjectId;
    }
    
    public String getDefaultInstanceSize() {
        return defaultInstanceSize;
    }
    
    public void setDefaultInstanceSize(String defaultInstanceSize) {
        this.defaultInstanceSize = defaultInstanceSize;
    }
    
    public String getDefaultRegion() {
        return defaultRegion;
    }
    
    public void setDefaultRegion(String defaultRegion) {
        this.defaultRegion = defaultRegion;
    }
    
    public String getDefaultCloudProvider() {
        return defaultCloudProvider;
    }
    
    public void setDefaultCloudProvider(String defaultCloudProvider) {
        this.defaultCloudProvider = defaultCloudProvider;
    }
    
    public boolean isInteractiveMode() {
        return interactiveMode;
    }
    
    public void setInteractiveMode(boolean interactiveMode) {
        this.interactiveMode = interactiveMode;
    }
    
    public String getDefaultDataPath() {
        return defaultDataPath;
    }
    
    public void setDefaultDataPath(String defaultDataPath) {
        this.defaultDataPath = defaultDataPath;
    }
    
    public String getDefaultLogPath() {
        return defaultLogPath;
    }
    
    public void setDefaultLogPath(String defaultLogPath) {
        this.defaultLogPath = defaultLogPath;
    }
    
    public Map<String, String> getCustomProperties() {
        if (customProperties == null) {
            customProperties = new HashMap<>();
        }
        return customProperties;
    }
    
    public void setCustomProperties(Map<String, String> customProperties) {
        this.customProperties = customProperties;
    }
    
    public Map<String, AtlasProfile> getAtlasProfiles() {
        if (atlasProfiles == null) {
            atlasProfiles = new HashMap<>();
        }
        return atlasProfiles;
    }
    
    public void setAtlasProfiles(Map<String, AtlasProfile> atlasProfiles) {
        this.atlasProfiles = atlasProfiles;
    }
    
    public String getDefaultAtlasProfile() {
        return defaultAtlasProfile;
    }
    
    public void setDefaultAtlasProfile(String defaultAtlasProfile) {
        this.defaultAtlasProfile = defaultAtlasProfile;
    }
    
    public AtlasProfile getAtlasProfile(String profileName) {
        return getAtlasProfiles().get(profileName);
    }
    
    @JsonIgnore
    public AtlasProfile getDefaultAtlasProfileObject() {
        if (defaultAtlasProfile != null) {
            return getAtlasProfile(defaultAtlasProfile);
        }
        // Return first profile if no default set
        return getAtlasProfiles().values().stream().findFirst().orElse(null);
    }
    
    public void addAtlasProfile(AtlasProfile profile) {
        getAtlasProfiles().put(profile.getName(), profile);
        // Set as default if it's the first profile
        if (defaultAtlasProfile == null || getAtlasProfiles().size() == 1) {
            defaultAtlasProfile = profile.getName();
        }
    }
    
    public void removeAtlasProfile(String profileName) {
        getAtlasProfiles().remove(profileName);
        // Clear default if it was the removed profile
        if (profileName.equals(defaultAtlasProfile)) {
            defaultAtlasProfile = getAtlasProfiles().keySet().stream().findFirst().orElse(null);
        }
    }
    
    // Legacy methods for backward compatibility
    @Deprecated
    public String getApiPublicKey() {
        // Try to get from default profile first, fall back to legacy field
        AtlasProfile defaultProfile = getDefaultAtlasProfileObject();
        if (defaultProfile != null) {
            return defaultProfile.getApiPublicKey();
        }
        return apiPublicKey;
    }
    
    @Deprecated
    public void setApiPublicKey(String apiPublicKey) {
        this.apiPublicKey = apiPublicKey;
    }
    
    @Deprecated
    public String getApiPrivateKey() {
        // Try to get from default profile first, fall back to legacy field
        AtlasProfile defaultProfile = getDefaultAtlasProfileObject();
        if (defaultProfile != null) {
            return defaultProfile.getApiPrivateKey();
        }
        return apiPrivateKey;
    }
    
    @Deprecated
    public void setApiPrivateKey(String apiPrivateKey) {
        this.apiPrivateKey = apiPrivateKey;
    }
    
    /**
     * Migrates legacy API credentials to the new profile system
     */
    public void migrateLegacyCredentials() {
        if (apiPublicKey != null && apiPrivateKey != null && getAtlasProfiles().isEmpty()) {
            AtlasProfile defaultProfile = new AtlasProfile("default", apiPublicKey, apiPrivateKey);
            addAtlasProfile(defaultProfile);
            // Clear legacy fields after migration
            apiPublicKey = null;
            apiPrivateKey = null;
        }
    }
    
    public boolean isWaitForClusterReady() {
        return waitForClusterReady;
    }
    
    public void setWaitForClusterReady(boolean waitForClusterReady) {
        this.waitForClusterReady = waitForClusterReady;
    }
    
    public int getClusterTimeoutSeconds() {
        return clusterTimeoutSeconds;
    }
    
    public void setClusterTimeoutSeconds(int clusterTimeoutSeconds) {
        this.clusterTimeoutSeconds = clusterTimeoutSeconds;
    }
}