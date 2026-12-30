package et.kushneta.model;

import java.util.Currency;

public class Customer extends User{
    public Customer(String userId, String displayname, String userName){
        super(userId, userName, displayname);

    }

    @Override
    public Role getRole() {
        return Role.CUSTOMER;
    }
}
