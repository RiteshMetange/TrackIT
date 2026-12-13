package com.ritesh.jobtracker;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.*;
public interface ApplicationEntityRepository extends JpaRepository<ApplicationEntity,Long> {
 List<ApplicationEntity> findByUserEmailOrderByAppliedDateDescIdDesc(String userEmail);
 Optional<ApplicationEntity> findByIdAndUserEmail(Long id,String userEmail);
 boolean existsByUserEmailAndGmailMessageId(String userEmail,String gmailMessageId);
 long countByUserEmail(String userEmail);
 long deleteByUserEmail(String userEmail);
 List<ApplicationEntity> findByUserEditedFalseAndSourceIn(Collection<String> sources);
 List<ApplicationEntity> findByUserEditedFalseAndSourceIsNull();
}
