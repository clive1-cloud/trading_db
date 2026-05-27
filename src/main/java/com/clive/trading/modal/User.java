//creating a user credential
package com.clive.trading.modal;

import com.clive.trading.domain.USER_ROLE;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.persistence.*;
import lombok.Data;

@Entity
@Data

public class User {
    @Id
    @GeneratedValue(strategy = GenerationType.AUTO)
    private Long id;

    private string fullName;
    private String email;
    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
    private String Password;

    @Embedded
        private  TwoFactorAuth twoFactorAuth= new TwoFactorAuth();

    private USER_ROLE role= USER_ROLE.ROLE_CUSTOMER
}
