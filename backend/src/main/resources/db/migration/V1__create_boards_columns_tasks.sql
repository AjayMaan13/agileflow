CREATE TABLE boards (
    id          BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    name        VARCHAR(100) NOT NULL,
    description VARCHAR(1000),
    created_at  TIMESTAMPTZ  NOT NULL,
    updated_at  TIMESTAMPTZ  NOT NULL
);

CREATE TABLE board_columns (
    id       BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    board_id BIGINT      NOT NULL REFERENCES boards (id) ON DELETE CASCADE,
    name     VARCHAR(50) NOT NULL,
    position INTEGER     NOT NULL,
    -- Deferred so reordering can renumber rows inside one transaction.
    CONSTRAINT uq_board_columns_position UNIQUE (board_id, position) DEFERRABLE INITIALLY DEFERRED
);

CREATE TABLE tasks (
    id          BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    column_id   BIGINT       NOT NULL REFERENCES board_columns (id) ON DELETE CASCADE,
    title       VARCHAR(200) NOT NULL,
    description VARCHAR(5000),
    priority    VARCHAR(10)  NOT NULL,
    due_date    DATE,
    position    INTEGER      NOT NULL,
    created_at  TIMESTAMPTZ  NOT NULL,
    updated_at  TIMESTAMPTZ  NOT NULL,
    CONSTRAINT uq_tasks_position UNIQUE (column_id, position) DEFERRABLE INITIALLY DEFERRED
);
