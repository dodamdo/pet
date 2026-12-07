package com.the.pet.repository;

import jakarta.persistence.EntityManager;
import com.the.pet.model.entity.NoShowEntity;
import com.the.pet.model.entity.OwnerEntity;
import com.the.pet.model.entity.ReserEntity;
import com.the.pet.model.entity.SchEntity;
import org.springframework.data.jpa.repository.support.JpaEntityInformation;
import org.springframework.data.jpa.repository.support.SimpleJpaRepository;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

/** Uses a query rather than EntityManager.find, which bypasses Hibernate's tenant filter. */
public class TenantRepositoryImpl<T, ID> extends SimpleJpaRepository<T, ID> {
    private final EntityManager entityManager;
    private final JpaEntityInformation<T, ?> information;

    public TenantRepositoryImpl(JpaEntityInformation<T, ?> information, EntityManager entityManager) {
        super(information, entityManager);
        this.information = information;
        this.entityManager = entityManager;
    }

    @Override
    public Optional<T> findById(ID id) {
        var builder = entityManager.getCriteriaBuilder();
        var query = builder.createQuery(information.getJavaType());
        var root = query.from(information.getJavaType());
        query.select(root).where(builder.equal(root.get(information.getIdAttribute().getName()), id));
        return entityManager.createQuery(query).getResultStream().findFirst();
    }

    @Override
    @Transactional
    public void deleteById(ID id) {
        findById(id).ifPresent(super::delete);
    }

    @Override
    @Transactional
    public <S extends T> S save(S entity) {
        if (!information.isNew(entity)) {
            @SuppressWarnings("unchecked") ID id = (ID) information.getId(entity);
            if (findById(id).isEmpty()) {
                throw new IllegalArgumentException("Record does not belong to the current business");
            }
        }
        Long petId = null;
        if (entity instanceof SchEntity schedule) petId = schedule.getPetId();
        else if (entity instanceof ReserEntity reservation) petId = reservation.getPetId();
        else if (entity instanceof OwnerEntity owner) petId = owner.getPetId();
        else if (entity instanceof NoShowEntity noShow) petId = noShow.getPetId();
        if (entity instanceof SchEntity || entity instanceof ReserEntity
                || entity instanceof OwnerEntity || entity instanceof NoShowEntity) {
            if (petId == null || entityManager.createQuery(
                    "select count(p) from PetEntity p where p.petId = :id", Long.class)
                    .setParameter("id", petId).getSingleResult() == 0) {
                throw new IllegalArgumentException("Pet does not belong to the current business");
            }
        }
        return super.save(entity);
    }
}
