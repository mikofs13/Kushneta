package et.kushneta.model;

public class Dispatcher extends User {



    public Dispatcher(String userId, String displayName, String userName){

    super(userId, userName, displayName);

    }

    @Override
    public Role getRole() {
        return Role.DISPATCHER;
    }


}
