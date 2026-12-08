import './ToggleSwitch.css';

interface Props {
    enabled: boolean;
    onChange: () => void;
    disabled?: boolean;
    title?: string;
}

export const ToggleSwitch = ({ enabled, onChange, disabled, title }: Props) => (
    <button
        type="button"
        role="switch"
        aria-checked={enabled}
        title={title}
        className={`switch ${enabled ? 'on' : 'off'}`}
        onClick={(e) => {
            e.stopPropagation();
            onChange();
        }}
        disabled={disabled}
    >
        <span className="switch-knob" />
    </button>
);
