import {
    ActionIcon,
    Button,
    Drawer,
    Select,
    Textarea,
    TextInput,
} from "@mantine/core";
import { notifications } from "@mantine/notifications";
import {
    IconArrowDown,
    IconArrowUp,
    IconPlus,
    IconX,
} from "@tabler/icons-react";
import { useEffect, useState } from "react";

import { saveAmsGroup } from "../services/printRecords";
import type { AmsGroup, Spool } from "../types";
import { getMaterialName } from "../utils/filament";
import { formatGrams } from "../utils/format";
import { SpoolSwatch } from "./SpoolSwatch";

interface AmsGroupFormDrawerProps {
    opened: boolean;
    onClose: () => void;
    spools: Spool[];
    balanceBySpool: Map<string, number>;
    group?: AmsGroup;
}

export function AmsGroupFormDrawer({
    opened,
    onClose,
    spools,
    balanceBySpool,
    group,
}: AmsGroupFormDrawerProps) {
    const [name, setName] = useState("");
    const [notes, setNotes] = useState("");
    const [spoolIds, setSpoolIds] = useState<string[]>([]);
    const [pendingSpoolId, setPendingSpoolId] = useState<string | null>(null);
    const [error, setError] = useState<string | null>(null);

    useEffect(() => {
        if (opened) {
            setName(group?.name ?? "");
            setNotes(group?.notes ?? "");
            setSpoolIds(group?.spoolIds ?? []);
            setPendingSpoolId(null);
            setError(null);
        }
    }, [opened, group?.id, group?.name, group?.notes, group?.spoolIds]);

    const spoolsById = new Map(spools.map((spool) => [spool.id, spool]));
    const usedSet = new Set(spoolIds);
    const availableSpools = spools.filter(
        (spool) => !spool.archivedAt && !usedSet.has(spool.id),
    );

    const addSelectedSpool = (selectedId: string | null) => {
        if (!selectedId || usedSet.has(selectedId)) return;
        setSpoolIds((prev) => [...prev, selectedId]);
        setPendingSpoolId(null);
        setError(null);
    };

    const moveSlot = (index: number, delta: -1 | 1) => {
        const target = index + delta;
        if (target < 0 || target >= spoolIds.length) return;
        setSpoolIds((prev) => {
            const copy = [...prev];
            const [item] = copy.splice(index, 1);
            copy.splice(target, 0, item);
            return copy;
        });
    };

    const removeSlot = (index: number) => {
        setSpoolIds((prev) => prev.filter((_, idx) => idx !== index));
    };

    const handleSubmit = async (event: React.FormEvent) => {
        event.preventDefault();
        if (!name.trim()) {
            setError("Enter a group name.");
            return;
        }
        if (spoolIds.length === 0) {
            setError("Add at least one spool to this group.");
            return;
        }
        try {
            await saveAmsGroup({ name, spoolIds, notes }, group);
            notifications.show({
                color: "teal",
                message: group ? "AMS group updated." : "AMS group created.",
            });
            onClose();
        } catch (err) {
            setError(
                err instanceof Error
                    ? err.message
                    : "Could not save AMS group.",
            );
        }
    };

    return (
        <Drawer
            opened={opened}
            onClose={onClose}
            title={group ? "Edit AMS group" : "New AMS group"}
            size="md"
            classNames={{
                content: "form-drawer-content",
                header: "form-drawer-header",
                body: "form-drawer-body",
                title: "form-drawer-title",
            }}
        >
            <form
                className="drawer-form"
                onSubmit={(event) => void handleSubmit(event)}
                noValidate
            >
                <div className="drawer-form-fields">
                    {error ? (
                        <p className="ams-form-error" role="alert">
                            {error}
                        </p>
                    ) : null}

                    <TextInput
                        label="Group name"
                        placeholder="e.g. AMS 1, Dual AMS"
                        withAsterisk
                        value={name}
                        onChange={(event) => setName(event.currentTarget.value)}
                    />

                    <div className="ams-slot-builder">
                        <div className="ams-slot-builder-head">
                            <span className="field-label">
                                Loaded spools ({spoolIds.length})
                            </span>
                        </div>

                        {spoolIds.length > 0 ? (
                            <ol className="ams-slot-edit-list">
                                {spoolIds.map((id, index) => {
                                    const spool = spoolsById.get(id);
                                    const balance = balanceBySpool.get(id);
                                    return (
                                        <li
                                            key={id}
                                            className="ams-slot-edit-row"
                                        >
                                            <span className="ams-slot-num">
                                                #{index + 1}
                                            </span>
                                            <SpoolSwatch
                                                size="small"
                                                color={spool?.color}
                                            />
                                            <div className="ams-slot-copy">
                                                <strong>
                                                    {spool?.name ??
                                                        "Missing spool"}
                                                </strong>
                                                <span>
                                                    {spool
                                                        ? `${getMaterialName(spool)}${balance !== undefined ? ` · ${formatGrams(balance)}` : ""}`
                                                        : "Unavailable"}
                                                </span>
                                            </div>
                                            <div className="ams-slot-actions">
                                                <ActionIcon
                                                    variant="subtle"
                                                    color="gray"
                                                    size="sm"
                                                    disabled={index === 0}
                                                    aria-label={`Move slot ${index + 1} up`}
                                                    onClick={() =>
                                                        moveSlot(index, -1)
                                                    }
                                                >
                                                    <IconArrowUp size={15} />
                                                </ActionIcon>
                                                <ActionIcon
                                                    variant="subtle"
                                                    color="gray"
                                                    size="sm"
                                                    disabled={
                                                        index ===
                                                        spoolIds.length - 1
                                                    }
                                                    aria-label={`Move slot ${index + 1} down`}
                                                    onClick={() =>
                                                        moveSlot(index, 1)
                                                    }
                                                >
                                                    <IconArrowDown size={15} />
                                                </ActionIcon>
                                                <ActionIcon
                                                    variant="subtle"
                                                    color="gray"
                                                    size="sm"
                                                    aria-label={`Remove ${spool?.name ?? "spool"}`}
                                                    onClick={() =>
                                                        removeSlot(index)
                                                    }
                                                >
                                                    <IconX size={15} />
                                                </ActionIcon>
                                            </div>
                                        </li>
                                    );
                                })}
                            </ol>
                        ) : (
                            <p className="ams-helper-text">
                                Add any number of spools in slot order. You can
                                change or reorder them anytime.
                            </p>
                        )}

                        <Select
                            label="Add spool to group"
                            placeholder={
                                availableSpools.length > 0
                                    ? "Choose a spool to add"
                                    : "No more active spools available"
                            }
                            searchable
                            disabled={availableSpools.length === 0}
                            leftSection={<IconPlus size={15} />}
                            data={availableSpools.map((spool) => ({
                                value: spool.id,
                                label: `${spool.name} · ${formatGrams(balanceBySpool.get(spool.id) ?? spool.initialWeightG)}`,
                            }))}
                            value={pendingSpoolId}
                            onChange={addSelectedSpool}
                        />
                    </div>

                    <Textarea
                        label="Notes"
                        placeholder="Printer slot setup or notes"
                        minRows={2}
                        value={notes}
                        onChange={(event) =>
                            setNotes(event.currentTarget.value)
                        }
                    />
                </div>

                <div className="drawer-form-footer">
                    <Button variant="default" onClick={onClose}>
                        Cancel
                    </Button>
                    <Button type="submit">
                        {group ? "Save changes" : "Create group"}
                    </Button>
                </div>
            </form>
        </Drawer>
    );
}
