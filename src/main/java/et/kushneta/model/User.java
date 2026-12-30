package et.kushneta.model;

public abstract class User {
    private final String userId;
    private final String userName;
    private String displayName;
    private boolean active = true;

    protected User(String userId, String userName, String displayName){
        if(userId == null || userId.isBlank()){
            throw new IllegalArgumentException("Id must be valid");

        }
        if(userName == null || userName.isBlank()){
            throw new IllegalArgumentException("Name must be valid");

        }
        if(userName.length() < 2){
            throw new IllegalArgumentException("The value of name is too short");
        }
        if(displayName == null || displayName.isBlank()){
            throw new IllegalArgumentException("Display name must be valid");

        }
        if(displayName.length() < 2){
            throw new IllegalArgumentException("The value of name is too short");
        }

        this.userId = userId;
        this.displayName = displayName;
        this.userName = userName;

    }

    public String getUserId() {
        return userId;
    }

    public String getDisplayName() {
        return displayName;
    }

    public String getUserName() {
        return userName;
    }

    public boolean isActive() {
        return active;
    }

    public void activate() {
        this.active = true;
    }

    public void deactivate() {
        this.active = false;
    }

    public void updateDisplayName(String displayName){
        if(displayName == null || displayName.isBlank()){
            throw new IllegalArgumentException("Display name must be valid");

        }
        if(displayName.length() < 2){
            throw new IllegalArgumentException("The value of name is too short");
        }

        this.displayName = displayName;
    }

    public abstract Role getRole();

}
