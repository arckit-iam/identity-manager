// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.identitymanager.adapters.tenancy;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.List;

import org.hibernate.cfg.AvailableSettings;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.orm.jpa.LocalContainerEntityManagerFactoryBean;
import org.springframework.orm.jpa.vendor.HibernateJpaVendorAdapter;
import org.springframework.orm.jpa.persistenceunit.PersistenceManagedTypes;

import arckit.identitymanager.adapters.provide.IdentityEntity;
import arckit.identitymanager.adapters.provide.TeamEntity;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;

/**
 * Isolation réelle avec Hibernate : le discriminant {@code @TenantId} et la résolution de l'entreprise courante
 * empêchent de lire, de retrouver par identifiant ou de modifier les données d'une autre entreprise.
 */
class TenantIsolationTest {

    private static LocalContainerEntityManagerFactoryBean factoryBean;
    private static EntityManagerFactory emf;

    @BeforeAll
    static void startHibernate() {
        factoryBean = new LocalContainerEntityManagerFactoryBean();
        factoryBean.setDataSource(new DriverManagerDataSource("jdbc:h2:mem:tenant-isolation;DB_CLOSE_DELAY=-1", "sa", ""));
        factoryBean.setManagedTypes(PersistenceManagedTypes.of(IdentityEntity.class.getName(),
                TeamEntity.class.getName()));
        factoryBean.setJpaVendorAdapter(new HibernateJpaVendorAdapter());
        factoryBean.getJpaPropertyMap().put(AvailableSettings.HBM2DDL_AUTO, "create-drop");
        factoryBean.getJpaPropertyMap().put(AvailableSettings.MULTI_TENANT_IDENTIFIER_RESOLVER,
                new CompanyIdentifierResolver());
        factoryBean.afterPropertiesSet();
        emf = factoryBean.getObject();
    }

    @AfterAll
    static void stopHibernate() {
        factoryBean.destroy();
    }

    private static Long createIdentityAs(String company, String employeeId) {
        return CompanyContext.callAs(company, () -> {
            EntityManager em = emf.createEntityManager();
            try {
                em.getTransaction().begin();
                IdentityEntity entity = new IdentityEntity();
                entity.setEmployeeId(employeeId);
                entity.setLastName("Martin " + company);
                em.persist(entity);
                em.getTransaction().commit();
                return entity.getId();
            } finally {
                em.close();
            }
        });
    }

    private static IdentityEntity findAs(String company, Long id) {
        return CompanyContext.callAs(company, () -> {
            EntityManager em = emf.createEntityManager();
            try {
                return em.find(IdentityEntity.class, id);
            } finally {
                em.close();
            }
        });
    }

    private static List<IdentityEntity> listAs(String company) {
        return CompanyContext.callAs(company, () -> {
            EntityManager em = emf.createEntityManager();
            try {
                return em.createQuery("select i from IdentityEntity i order by i.employeeId", IdentityEntity.class)
                        .getResultList();
            } finally {
                em.close();
            }
        });
    }

    @Test
    void rowsAreStampedWithTheCompanyOfTheSession() {
        Long id = createIdentityAs("acme", "I000001");

        IdentityEntity found = findAs("acme", id);

        assertNotNull(found);
        assertEquals("acme", found.getCompany());
    }

    @Test
    void anotherCompanyCannotFindByIdentifierNorList() {
        Long id = createIdentityAs("acme", "I000010");
        createIdentityAs("globex", "I000010");

        assertNull(findAs("globex", id));
        assertNull(findAs("default", id));
        assertEquals(List.of("acme"), listAs("acme").stream().filter(i -> "I000010".equals(i.getEmployeeId()))
                .map(IdentityEntity::getCompany).toList());
        assertEquals(List.of("globex"), listAs("globex").stream().filter(i -> "I000010".equals(i.getEmployeeId()))
                .map(IdentityEntity::getCompany).toList());
    }

    @Test
    void anotherCompanyCannotUpdateNorDelete() {
        Long id = createIdentityAs("acme", "I000020");

        int updated = CompanyContext.callAs("globex", () -> {
            EntityManager em = emf.createEntityManager();
            try {
                em.getTransaction().begin();
                int n = em.createQuery("update IdentityEntity i set i.lastName = 'pirate' where i.employeeId = 'I000020'")
                        .executeUpdate();
                int d = em.createQuery("delete from IdentityEntity i where i.employeeId = 'I000020'").executeUpdate();
                em.getTransaction().commit();
                return n + d;
            } finally {
                em.close();
            }
        });

        assertEquals(0, updated);
        assertEquals("Martin acme", findAs("acme", id).getLastName());
    }

    @Test
    void withoutContextTheDeploymentCompanyIsDefault() {
        Long id = CompanyContext.callAs(null, () -> createIdentityAs(null, "I000030"));

        assertEquals("default", findAs("default", id).getCompany());
        assertNull(findAs("acme", id));
    }
}
