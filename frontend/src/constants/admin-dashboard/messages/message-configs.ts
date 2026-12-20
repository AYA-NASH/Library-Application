export type MessageStatus =
    | "Open"
    | "Resolved";

export const MessageStatusBadgesConfig = {
    Open: {
        label: "Open",
        variant: "bg-primary/10 text-primary",
        borderColor: "border-l-primary",
    },
    Resolved: {
        label: "Resolved",
        variant: "secondary",
        borderColor: "border-l-secondary",
    },
}