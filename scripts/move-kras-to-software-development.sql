-- Moves every ACTIVE KRA from department "Technical" to "Software Development",
-- keeping its project. KPAs, employee assignments and tasks stay on the KRA.
-- Inactive KRAs are left where they are.
--
-- Departments are looked up by name because ids can differ between dev and prod.
-- Runs as one block: any problem raises an error and changes nothing.
-- Safe to run again (a second run moves 0 KRAs).
DO $$
DECLARE
    from_id bigint;
    to_id   bigint;
    linked  int;
    moved   int;
BEGIN
    SELECT id INTO STRICT from_id FROM departments WHERE department_name = 'Technical';
    SELECT id INTO STRICT to_id   FROM departments WHERE department_name = 'Software Development' AND is_active;

    -- Link the target department to each project that still has an active KRA to move.
    INSERT INTO project_departments (project_id, department_id, is_active, created_at, updated_at)
    SELECT DISTINCT pd.project_id, to_id, true, localtimestamp, localtimestamp
    FROM project_kras k
    JOIN project_departments pd ON pd.id = k.project_department_id
    WHERE pd.department_id = from_id AND k.is_active
    ON CONFLICT (project_id, department_id) DO NOTHING;
    GET DIAGNOSTICS linked = ROW_COUNT;

    IF EXISTS (
        SELECT 1
        FROM project_kras k
        JOIN project_departments s ON s.id = k.project_department_id
        JOIN project_departments t ON t.project_id = s.project_id AND t.department_id = to_id
        WHERE s.department_id = from_id AND k.is_active AND NOT t.is_active
    ) THEN
        RAISE EXCEPTION 'Software Development is assigned to one of these projects but that assignment is inactive';
    END IF;

    -- A KRA name already used in the target fails on uk_project_department_kra_name.
    UPDATE project_kras k
    SET project_department_id = t.id, updated_at = localtimestamp
    FROM project_departments s
    JOIN project_departments t ON t.project_id = s.project_id AND t.department_id = to_id
    WHERE s.id = k.project_department_id AND s.department_id = from_id AND k.is_active;
    GET DIAGNOSTICS moved = ROW_COUNT;

    RAISE NOTICE 'Project links created: %, KRAs moved: %', linked, moved;
END $$;
