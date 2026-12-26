import {
    Alert,
    Button,
    FileButton,
    type MantineColorScheme,
    SegmentedControl,
    useMantineColorScheme,
} from "@mantine/core";
import { modals } from "@mantine/modals";
import { notifications } from "@mantine/notifications";
import {
    IconDeviceDesktop,
    IconDownload,
    IconFileCheck,
    IconInfoCircle,
    IconLock,
    IconMoon,
    IconSun,
    IconUpload,
} from "@tabler/icons-react";
import { useState } from "react";

import { PageHeader } from "../components/PageHeader";
import { useInventoryData } from "../hooks/useInventoryData";
import type { FilamentBackup } from "../types";
import {
    downloadBackup,
    parseBackup,
    replaceWithBackup,
} from "../utils/backup";
import { formatDateTime } from "../utils/format";

function countLabel(count: number, singular: string) {
    return `${count} ${count === 1 ? singular : `${singular}s`}`;
}

export function SettingsPage() {
    const { colorScheme, setColorScheme } = useMantineColorScheme();
    const { spools, prints, adjustments } = useInventoryData();
    const [preview, setPreview] = useState<FilamentBackup>();
    const [fileName, setFileName] = useState("");

    const exportData = async () => {
        await downloadBackup();
        notifications.show({
            color: "teal",
            title: "Backup downloaded",
            message: "Store the JSON file somewhere safe.",
        });
    };

    const selectFile = async (file: File | null) => {
        if (!file) return;
        setFileName(file.name);
        try {
            setPreview(parseBackup(await file.text()));
        } catch (error) {
            setPreview(undefined);
            notifications.show({
                color: "red",
                title: "Could not read backup",
                message:
                    error instanceof Error
                        ? error.message
                        : "The backup is invalid.",
            });
        }
    };

    const restore = () => {
        if (!preview) return;
        modals.openConfirmModal({
            title: "Replace all local data?",
            children: (
                <div className="confirm-copy">
                    <p>
                        This replaces the current{" "}
                        {countLabel(spools.length, "spool")} and all history
                        with the contents of <strong>{fileName}</strong>.
                    </p>
                    <Alert color="orange" icon={<IconInfoCircle size={17} />}>
                        Download a backup first if you may need the current data
                        again.
                    </Alert>
                </div>
            ),
            labels: { confirm: "Replace and restore", cancel: "Cancel" },
            confirmProps: { color: "red" },
            onConfirm: async () => {
                try {
                    await replaceWithBackup(preview);
                    setPreview(undefined);
                    setFileName("");
                    notifications.show({
                        color: "teal",
                        title: "Backup restored",
                        message: "Local data now matches this file.",
                    });
                } catch {
                    notifications.show({
                        color: "red",
                        title: "Restore failed",
                        message: "Your existing data was not changed.",
                    });
                }
            },
        });
    };

    return (
        <div className="page-stack settings-page">
            <PageHeader title="Settings" />

            <section
                className="panel settings-panel"
                aria-labelledby="settings-appearance-heading"
            >
                <div className="settings-panel-copy">
                    <h2 id="settings-appearance-heading">Appearance</h2>
                    <p>
                        Choose a theme for Spoolbook. System follows your device
                        preference.
                    </p>
                </div>
                <SegmentedControl
                    aria-label="Theme preference"
                    value={colorScheme}
                    onChange={(value) =>
                        setColorScheme(value as MantineColorScheme)
                    }
                    data={[
                        {
                            value: "dark",
                            label: (
                                <span className="theme-segment">
                                    <IconMoon size={15} aria-hidden="true" />
                                    Dark
                                </span>
                            ),
                        },
                        {
                            value: "light",
                            label: (
                                <span className="theme-segment">
                                    <IconSun size={15} aria-hidden="true" />
                                    Light
                                </span>
                            ),
                        },
                        {
                            value: "auto",
                            label: (
                                <span className="theme-segment">
                                    <IconDeviceDesktop
                                        size={15}
                                        aria-hidden="true"
                                    />
                                    System
                                </span>
                            ),
                        },
                    ]}
                />
            </section>

            <section
                className="content-section"
                aria-labelledby="settings-data-heading"
            >
                <div className="section-heading">
                    <h2 id="settings-data-heading">Data & backup</h2>
                </div>

                <div className="data-summary">
                    <p>
                        <IconLock size={16} aria-hidden="true" />
                        Stored locally. Clearing site data removes it.
                    </p>
                    <p className="data-counts">
                        {countLabel(spools.length, "spool")} ·{" "}
                        {countLabel(prints.length, "print")} ·{" "}
                        {countLabel(adjustments.length, "adjustment")}
                    </p>
                </div>

                <div className="data-actions settings-data-actions">
                    <section className="panel data-panel">
                        <div className="data-panel-heading">
                            <h3>Download backup</h3>
                            <IconDownload size={19} aria-hidden="true" />
                        </div>
                        <p>
                            Includes all spools and history in one JSON file.
                            The file is not encrypted.
                        </p>
                        <div className="data-panel-action">
                            <Button
                                leftSection={<IconDownload size={17} />}
                                onClick={() => void exportData()}
                            >
                                Download backup
                            </Button>
                        </div>
                    </section>

                    <section className="panel data-panel">
                        <div className="data-panel-heading">
                            <h3>Restore backup</h3>
                            <IconUpload size={19} aria-hidden="true" />
                        </div>
                        <p>
                            Choose a Spoolbook JSON backup. Restoring replaces
                            all local data after you confirm.
                        </p>
                        <div className="data-panel-action">
                            <FileButton
                                onChange={(file) => void selectFile(file)}
                                accept="application/json,.json"
                            >
                                {(props) => (
                                    <Button
                                        variant="default"
                                        leftSection={<IconUpload size={17} />}
                                        {...props}
                                    >
                                        Choose file
                                    </Button>
                                )}
                            </FileButton>
                        </div>

                        {preview ? (
                            <div className="backup-preview">
                                <IconFileCheck size={19} aria-hidden="true" />
                                <div>
                                    <strong>{fileName}</strong>
                                    <p>
                                        {countLabel(
                                            preview.spools.length,
                                            "spool",
                                        )}{" "}
                                        ·{" "}
                                        {countLabel(
                                            preview.prints.length,
                                            "print",
                                        )}{" "}
                                        ·{" "}
                                        {countLabel(
                                            preview.adjustments.length,
                                            "adjustment",
                                        )}
                                    </p>
                                    <p>
                                        Exported{" "}
                                        {formatDateTime(preview.exportedAt)}
                                    </p>
                                </div>
                            </div>
                        ) : null}

                        <div className="data-panel-action">
                            <Button
                                variant="light"
                                disabled={!preview}
                                onClick={restore}
                            >
                                Restore backup
                            </Button>
                        </div>
                    </section>
                </div>
            </section>
        </div>
    );
}
