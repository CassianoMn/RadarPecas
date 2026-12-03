import { useEffect, useId } from 'react';
import type { ButtonHTMLAttributes, CSSProperties, InputHTMLAttributes, ReactNode } from 'react';
import {
  ArrowLeft,
  Camera,
  Check,
  Eye,
  EyeOff,
  Filter,
  Loader2,
  Lock,
  Mail,
  Mic,
  Pencil,
  Search,
  Star,
  Trash2,
  User,
  X,
} from 'lucide-react';

import radarLogoWebp128 from '../assets/radarPecasLogo-128.webp';
import radarLogoWebp256 from '../assets/radarPecasLogo-256.webp';
import radarLogoPng128 from '../assets/radarPecasLogo-128.png';

export function RadarLogo({ size = 36 }: { size?: number }) {
  return (
    <picture style={{ display: 'block', width: size, height: size, flexShrink: 0 }}>
      <source
        srcSet={`${radarLogoWebp128} 128w, ${radarLogoWebp256} 256w`}
        sizes={`${size}px`}
        type="image/webp"
      />
      <img
        src={radarLogoPng128}
        alt="RadarPeças Logo"
        width={size}
        height={size}
        loading="eager"
        fetchPriority="high"
        decoding="async"
        style={{
          width: size,
          height: size,
          objectFit: 'contain',
          borderRadius: '50%',
          display: 'block',
        }}
      />
    </picture>
  );
}

export const SearchIcon = ({ size = 18 }: { size?: number }) => <Search size={size} strokeWidth={2.2} aria-hidden="true" />;
export const MicIcon = ({ size = 18 }: { size?: number }) => <Mic size={size} aria-hidden="true" />;
export const FilterIcon = ({ size = 16 }: { size?: number }) => <Filter size={size} aria-hidden="true" />;
export const ArrowLeftIcon = ({ size = 20 }: { size?: number }) => <ArrowLeft size={size} strokeWidth={2.5} aria-hidden="true" />;
export const StarIcon = ({ size = 16, filled = true }: { size?: number; filled?: boolean }) => (
  <Star size={size} fill={filled ? 'var(--accent-gold)' : 'none'} color="var(--accent-gold)" aria-hidden="true" />
);
export const CameraPlusIcon = ({ size = 32 }: { size?: number }) => <Camera size={size} aria-hidden="true" />;
export const CheckIcon = ({ size = 16 }: { size?: number }) => <Check size={size} strokeWidth={2.5} aria-hidden="true" />;
export const TrashIcon = ({ size = 16 }: { size?: number }) => <Trash2 size={size} aria-hidden="true" />;
export const EditIcon = ({ size = 16 }: { size?: number }) => <Pencil size={size} aria-hidden="true" />;
export const MailIcon = ({ size = 18 }: { size?: number }) => <Mail size={size} aria-hidden="true" />;
export const LockIcon = ({ size = 18 }: { size?: number }) => <Lock size={size} aria-hidden="true" />;
export const UserIcon = ({ size = 18 }: { size?: number }) => <User size={size} aria-hidden="true" />;
export const EyeIcon = ({ size = 18 }: { size?: number }) => <Eye size={size} aria-hidden="true" />;
export const EyeOffIcon = ({ size = 18 }: { size?: number }) => <EyeOff size={size} aria-hidden="true" />;

type ButtonVariant = 'primary' | 'ghost' | 'outline' | 'danger';

interface ButtonProps extends ButtonHTMLAttributes<HTMLButtonElement> {
  variant?: ButtonVariant;
  block?: boolean;
}

export function Button({ variant = 'primary', block = false, className = '', ...rest }: ButtonProps) {
  const classes = [
    'btn',
    variant === 'ghost' && 'btn-ghost',
    variant === 'outline' && 'btn-outline',
    variant === 'danger' && 'btn-danger',
    block && 'btn-block',
    className,
  ]
    .filter(Boolean)
    .join(' ');
  return <button className={classes} {...rest} />;
}

interface FieldProps {
  label: string;
  error?: string;
  children: ReactNode;
}

export function Field({ label, error, children }: FieldProps) {
  return (
    <label className="field">
      <span className="field-label-mono">{label}</span>
      {children}
      {error ? <small style={{ color: 'var(--accent-red)', fontSize: '0.8rem', marginTop: 2 }}>{error}</small> : null}
    </label>
  );
}

export function TextInput(props: InputHTMLAttributes<HTMLInputElement>) {
  return <input className="input" {...props} />;
}

interface InputWithIconProps extends InputHTMLAttributes<HTMLInputElement> {
  icon: ReactNode;
  action?: ReactNode;
}

export function InputWithIcon({ icon, action, ...rest }: InputWithIconProps) {
  return (
    <div className="input-with-icon-wrap">
      <span className="input-icon-left" aria-hidden="true">
        {icon}
      </span>
      <input className="input" {...rest} />
      {action}
    </div>
  );
}

export function Chip({
  children,
  variant,
}: {
  children: ReactNode;
  variant?: 'promo' | 'muted';
}) {
  const classes = ['chip', variant === 'promo' && 'chip-promo', variant === 'muted' && 'chip-muted']
    .filter(Boolean)
    .join(' ');
  return <span className={classes}>{children}</span>;
}

export function Card({
  title,
  children,
  footer,
  style,
}: {
  title?: string;
  children: ReactNode;
  footer?: ReactNode;
  style?: CSSProperties;
}) {
  return (
    <article className="card" style={style}>
      {title && <h3 style={{ marginBottom: 12 }}>{title}</h3>}
      <div>{children}</div>
      {footer ? <div style={{ marginTop: 14 }}>{footer}</div> : null}
    </article>
  );
}

interface ModalProps {
  open: boolean;
  onClose: () => void;
  title: ReactNode;
  subtitle?: ReactNode;
  icon?: ReactNode;
  disabled?: boolean;
  closeLabel?: string;
  backdropClassName?: string;
  cardClassName?: string;
  cardStyle?: CSSProperties;
  children: ReactNode;
}

export function Modal({
  open,
  onClose,
  title,
  subtitle,
  icon,
  disabled = false,
  closeLabel = 'Fechar',
  backdropClassName = 'modal-backdrop',
  cardClassName = 'modal-card',
  cardStyle,
  children,
}: ModalProps) {
  const titleId = useId();

  useEffect(() => {
    if (!open) return undefined;
    function handleKeyDown(event: KeyboardEvent) {
      if (event.key === 'Escape' && !disabled) onClose();
    }
    document.addEventListener('keydown', handleKeyDown);
    return () => document.removeEventListener('keydown', handleKeyDown);
  }, [open, disabled, onClose]);

  if (!open) return null;

  return (
    <div
      className={backdropClassName}
      onClick={() => {
        if (!disabled) onClose();
      }}
    >
      <div
        role="dialog"
        aria-modal="true"
        aria-labelledby={titleId}
        className={cardClassName}
        style={cardStyle}
        onClick={(e) => e.stopPropagation()}
      >
        <div className="modal-header">
          <div style={{ display: 'flex', alignItems: subtitle ? 'flex-start' : 'center', gap: 10, minWidth: 0 }}>
            {icon}
            <div style={{ minWidth: 0 }}>
              <h3 id={titleId} className="modal-title">
                {title}
              </h3>
              {subtitle}
            </div>
          </div>
          <button
            type="button"
            className="modal-close-btn"
            onClick={onClose}
            disabled={disabled}
            aria-label={closeLabel}
          >
            <X size={18} aria-hidden="true" />
          </button>
        </div>
        {children}
      </div>
    </div>
  );
}

export function Loading({ text = 'Carregando...' }: { text?: string }) {
  return (
    <div
      style={{
        padding: '32px 16px',
        textAlign: 'center',
        color: 'var(--text-muted)',
        background: 'var(--surface)',
        borderRadius: 'var(--radius-lg)',
        border: '1px dashed var(--border)',
        margin: '16px 0',
      }}
    >
      <div style={{ display: 'inline-flex', marginBottom: 8, color: 'var(--primary)' }}>
        <Loader2 size={24} className="icon-spin" aria-hidden="true" />
      </div>
      <div>{text}</div>
    </div>
  );
}

export function EmptyState({ text = 'Nada por aqui ainda.' }: { text?: string }) {
  return (
    <div
      style={{
        padding: '36px 16px',
        textAlign: 'center',
        color: 'var(--text-muted)',
        background: 'var(--surface)',
        borderRadius: 'var(--radius-lg)',
        border: '1px dashed var(--border)',
        margin: '16px 0',
      }}
    >
      <div style={{ display: 'inline-flex', marginBottom: 8, color: 'var(--text-muted)' }}>
        <Search size={32} aria-hidden="true" />
      </div>
      <p style={{ margin: 0, fontSize: '0.95rem' }}>{text}</p>
    </div>
  );
}

export function ErrorState({
  text = 'Algo deu errado. Tente de novo.',
  onRetry,
}: {
  text?: string;
  onRetry?: () => void;
}) {
  return (
    <div
      style={{
        padding: '24px 16px',
        textAlign: 'center',
        color: 'var(--accent-red)',
        background: 'var(--danger-bg)',
        borderRadius: 'var(--radius-lg)',
        border: '1px solid var(--danger-border)',
        margin: '16px 0',
      }}
      role="alert"
    >
      <p style={{ margin: 0, fontWeight: 600 }}>{text}</p>
      {onRetry ? (
        <Button type="button" variant="outline" onClick={onRetry} style={{ marginTop: 12 }}>
          Tentar de novo
        </Button>
      ) : null}
    </div>
  );
}
