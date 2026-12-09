SELECT EXISTS(SELECT 1 FROM category WHERE id = :id AND status_id = :statusId)
