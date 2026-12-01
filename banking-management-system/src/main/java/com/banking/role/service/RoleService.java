package com.banking.role.service;

import com.banking.common.enums.RoleName;
import com.banking.role.entity.Role;

public interface RoleService {

    Role getRole(RoleName name);
}
