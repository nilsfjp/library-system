package base;

import member.Member;

import java.sql.SQLException;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

public abstract class BaseService<T, ID> {

    protected abstract BaseRepository<T, ID> getRepository();

    protected Optional<T> getById(ID id) throws SQLException {
        validateId(id);
        return getRepository().getById(id);
    }

    protected List<T> getAll() throws SQLException {
        return getRepository().getAll();
    }

    protected void save(T entity) throws SQLException {
        validate(entity);
        getRepository().save(entity);
    }

    protected void update(T entity) throws SQLException {
        validate(entity);
        getRepository().update(entity);
    }

    protected void deleteById(ID id) throws SQLException {
        validateId(id);
        getRepository().deleteById(id);
    }

    protected void validate(T entity) {
        if (entity == null) {
            throw new IllegalArgumentException("entity must not be null");
        }
    }

    protected void validateId(ID id) {
        if (id == null) {
            throw new IllegalArgumentException("id must not be null");
        }
    }

    protected void validateAuthenticatedUser(Member currentMember) {
        if (currentMember == null) {
            throw new IllegalArgumentException("User is not authorized.");
        }
    }

    protected void validateLibrarianAccess(Member currentMember) {
        validateAuthenticatedUser(currentMember);

        if (!"LIBRARIAN".equalsIgnoreCase(currentMember.getRole())) {
            throw new IllegalArgumentException("Access denied.");
        }
    }

    protected void validateSelfOrLibrarianAccess(Member currentMember, Integer targetMemberId) {
        validateAuthenticatedUser(currentMember);

        if (!"LIBRARIAN".equalsIgnoreCase(currentMember.getRole())
                && !Objects.equals(currentMember.getId(), targetMemberId)) {
            throw new IllegalArgumentException("Access denied.");
        }
    }

    protected void validateSelfAccess(Member currentMember, Integer targetMemberId) {
        validateAuthenticatedUser(currentMember);

        if (!Objects.equals(currentMember.getId(), targetMemberId)) {
            throw new IllegalArgumentException("Access denied.");
        }
    }
}
