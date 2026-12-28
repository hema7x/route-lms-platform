package com.route.lms.common.seed;

import com.route.lms.IntegrationTest;
import com.route.lms.common.error.ApiException;
import com.route.lms.user.entity.Role;
import com.route.lms.user.entity.User;
import com.route.lms.user.repository.UserRepository;
import com.route.lms.user.service.UserService;
import jakarta.persistence.EntityManager;
import jakarta.validation.Validator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@IntegrationTest
@Transactional
class FirstAdminCreatorTests {

    @Autowired UserRepository users;
    @Autowired UserService userService;
    @Autowired Validator validator;
    @Autowired PasswordEncoder encoder;
    @Autowired EntityManager em;

    @BeforeEach
    void removeAdmins() {
        em.createQuery("update User u set u.role = :instructor where u.role = :admin")
                .setParameter("instructor", Role.INSTRUCTOR).setParameter("admin", Role.ADMIN).executeUpdate();
        em.clear();
    }

    @Test
    void createsTheAdminOnlyOnce() {
        creator("First@Example.test", "Secret-2027").create();
        creator("second@example.test", "Other-2027").create();

        User admin = users.findByEmail("first@example.test").orElseThrow();
        assertThat(admin.getRole()).isEqualTo(Role.ADMIN);
        assertThat(encoder.matches("Secret-2027", admin.getPassword())).isTrue();
        assertThat(users.existsByEmail("second@example.test")).isFalse();
    }

    @Test
    void refusesMissingOrWeakSettingsWithoutShowingThePassword() {
        assertThatThrownBy(() -> creator("", "").create()).isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("LMS_ADMIN_EMAIL");
        assertThatThrownBy(() -> creator("a@example.test", "weakpass").create())
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("password must have at least")
                .hasMessageNotContaining("weakpass");
        assertThat(users.existsByRole(Role.ADMIN)).isFalse();
    }

    @Test
    void neverTurnsAnExistingUserIntoAnAdmin() {
        users.save(User.builder().fullName("A Student").email("taken@example.test").password("unused")
                .role(Role.STUDENT).build());
        assertThatThrownBy(() -> creator("taken@example.test", "Secret-2027").create())
                .isInstanceOf(ApiException.class);
        assertThat(users.findByEmail("taken@example.test").orElseThrow().getRole()).isEqualTo(Role.STUDENT);
    }

    private FirstAdminCreator creator(String email, String password) {
        return new FirstAdminCreator(users, userService, validator, email, password);
    }
}
