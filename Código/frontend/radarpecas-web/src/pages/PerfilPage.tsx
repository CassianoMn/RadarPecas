import { useEffect, useId, useState } from 'react';
import type { FormEvent } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { AlertTriangle, X } from 'lucide-react';
import { useAuth } from '../auth/useAuth';
import { useActiveMoto } from '../context/useActiveMoto';
import { api, ApiError } from '../lib/api';
import type { GaragemItem } from '../types';
import {
  ArrowLeftIcon,
  Button,
  CheckIcon,
  EyeIcon,
  EyeOffIcon,
  Field,
  LockIcon,
  MailIcon,
  TextInput,
  UserIcon,
} from '../components/ui';

export function PerfilPage() {
  const { user, updateProfile, deleteAccount, refreshUser, logout } = useAuth();
  const { activeMoto } = useActiveMoto();
  const navigate = useNavigate();
  const deleteTitleId = useId();

  // Estados dos campos
  const [nome, setNome] = useState(user?.nome ?? '');
  const [email, setEmail] = useState(user?.email ?? '');
  const [senhaAtual, setSenhaAtual] = useState('');
  const [novaSenha, setNovaSenha] = useState('');
  const [confirmarNovaSenha, setConfirmarNovaSenha] = useState('');

  // Toggles de visibilidade de senha
  const [showSenhaAtual, setShowSenhaAtual] = useState(false);
  const [showNovaSenha, setShowNovaSenha] = useState(false);
  const [showConfirmarSenha, setShowConfirmarSenha] = useState(false);

  // Estados de feedback
  const [saving, setSaving] = useState(false);
  const [successMsg, setSuccessMsg] = useState('');
  const [errorMsg, setErrorMsg] = useState('');

  // Resumo da garagem
  const [totalMotos, setTotalMotos] = useState<number | null>(null);

  // Modal de exclusão de conta (LGPD)
  const [deleteModalOpen, setDeleteModalOpen] = useState(false);
  const [deletePassword, setDeletePassword] = useState('');
  const [showDeletePassword, setShowDeletePassword] = useState(false);
  const [deleteConfirmChecked, setDeleteConfirmChecked] = useState(false);
  const [deletingAccount, setDeletingAccount] = useState(false);
  const [deleteError, setDeleteError] = useState('');

  // Sincroniza campos se o usuário mudar
  useEffect(() => {
    if (user) {
      setNome(user.nome);
      setEmail(user.email);
    }
  }, [user]);

  // Carrega contagem da garagem
  useEffect(() => {
    api<GaragemItem[]>('/garagem')
      .then((motos) => setTotalMotos(motos ? motos.length : 0))
      .catch(() => setTotalMotos(null));
  }, []);

  async function handleSubmit(e: FormEvent) {
    e.preventDefault();
    setSuccessMsg('');
    setErrorMsg('');

    if (!nome.trim()) {
      setErrorMsg('O nome completo é obrigatório.');
      return;
    }

    if (!email.trim() || !email.includes('@') || !email.includes('.')) {
      setErrorMsg('Informe um endereço de e-mail válido.');
      return;
    }

    // Se preencheu algum campo de senha
    const querAlterarSenha = Boolean(senhaAtual || novaSenha || confirmarNovaSenha);

    if (querAlterarSenha) {
      if (!senhaAtual) {
        setErrorMsg('Informe sua senha atual para autorizar a alteração de senha.');
        return;
      }
      if (!novaSenha || novaSenha.length < 8 || !/[A-Za-z]/.test(novaSenha) || !/[0-9]/.test(novaSenha)) {
        setErrorMsg('A nova senha deve ter no mínimo 8 caracteres, com letras e números.');
        return;
      }
      if (novaSenha !== confirmarNovaSenha) {
        setErrorMsg('A confirmação da nova senha não coincide.');
        return;
      }
    }

    setSaving(true);
    try {
      await updateProfile({
        nome: nome.trim(),
        email: email.trim().toLowerCase(),
        senhaAtual: querAlterarSenha ? senhaAtual : undefined,
        novaSenha: querAlterarSenha ? novaSenha : undefined,
      });

      setSuccessMsg('Seus dados foram atualizados com sucesso!');
      // Limpa os campos de senha
      setSenhaAtual('');
      setNovaSenha('');
      setConfirmarNovaSenha('');
      await refreshUser();
    } catch (err) {
      setErrorMsg(
        err instanceof ApiError
          ? err.message
          : 'Não foi possível atualizar o perfil. Verifique os dados e tente novamente.',
      );
    } finally {
      setSaving(false);
    }
  }

  function handleReset() {
    if (user) {
      setNome(user.nome);
      setEmail(user.email);
    }
    setSenhaAtual('');
    setNovaSenha('');
    setConfirmarNovaSenha('');
    setErrorMsg('');
    setSuccessMsg('');
  }

  function handleLogout() {
    if (window.confirm('Deseja realmente sair da sua conta?')) {
      logout();
      navigate('/login');
    }
  }

  function openDeleteModal() {
    setDeletePassword('');
    setShowDeletePassword(false);
    setDeleteConfirmChecked(false);
    setDeleteError('');
    setDeleteModalOpen(true);
  }

  function closeDeleteModal() {
    if (deletingAccount) return;
    setDeleteModalOpen(false);
  }

  useEffect(() => {
    if (!deleteModalOpen) return undefined;

    function handleKeyDown(event: KeyboardEvent) {
      if (event.key === 'Escape' && !deletingAccount) {
        setDeleteModalOpen(false);
      }
    }

    document.addEventListener('keydown', handleKeyDown);
    return () => document.removeEventListener('keydown', handleKeyDown);
  }, [deleteModalOpen, deletingAccount]);

  async function handleConfirmDeleteAccount(e: FormEvent) {
    e.preventDefault();
    setDeleteError('');

    if (!deletePassword) {
      setDeleteError('Informe sua senha atual para confirmar a exclusão.');
      return;
    }

    if (!deleteConfirmChecked) {
      setDeleteError('Marque a caixa de confirmação para prosseguir com a exclusão permanente.');
      return;
    }

    setDeletingAccount(true);
    try {
      await deleteAccount(deletePassword);
      navigate('/login', { replace: true });
    } catch (err) {
      setDeleteError(
        err instanceof ApiError
          ? err.message
          : 'Não foi possível excluir a conta. Verifique sua senha e tente novamente.',
      );
    } finally {
      setDeletingAccount(false);
    }
  }

  const userInitials = (user?.nome ?? 'U')
    .trim()
    .split(/\s+/)
    .map((p) => p[0])
    .slice(0, 2)
    .join('')
    .toUpperCase();

  return (
    <div className="perfil-page-container">
      {/* Navegação de Topo / Breadcrumb */}
      <nav className="perfil-breadcrumb" aria-label="Navegação">
        <Link to="/" className="perfil-back-link">
          <ArrowLeftIcon size={18} />
          <span>Voltar para Início</span>
        </Link>
        <span className="perfil-breadcrumb-separator">/</span>
        <span className="perfil-breadcrumb-current">Gerenciar Conta</span>
      </nav>

      {/* Cabeçalho da Página */}
      <header className="perfil-header">
        <div className="perfil-header-title-box">
          <h1 className="perfil-title">Gerenciar Conta</h1>
          <p className="perfil-subtitle">
            Consulte e atualize seus dados cadastrais, e-mail e credenciais de segurança.
          </p>
        </div>
      </header>

      {/* Card de Identidade do Usuário */}
      <div className="perfil-identity-card">
        <div className="perfil-avatar-circle" aria-hidden="true">
          {userInitials}
        </div>
        <div className="perfil-identity-info">
          <div className="perfil-identity-name-row">
            <h2 className="perfil-user-name">{user?.nome}</h2>
            <span className="perfil-role-badge">
              {user?.tipoUsuario === 'LOJISTA' ? 'Lojista' : 'Motociclista'}
            </span>
          </div>
          <p className="perfil-user-email">{user?.email}</p>
        </div>
      </div>

      {/* Mensagens de Sucesso e Erro */}
      {successMsg && (
        <div className="perfil-alert-success" role="status">
          <CheckIcon size={20} />
          <span>{successMsg}</span>
        </div>
      )}

      {errorMsg && (
        <div className="perfil-alert-error" role="alert">
          <span>{errorMsg}</span>
        </div>
      )}

      {/* Grid de Conteúdo: Formulário e Painel Lateral */}
      <div className="perfil-grid">
        {/* Coluna Principal: Formulário */}
        <main className="perfil-main-column">
          <form onSubmit={handleSubmit} className="perfil-form" noValidate>
            {/* Seção 1: Dados Pessoais */}
            <section className="perfil-section-card">
              <div className="perfil-section-header">
                <div className="perfil-section-icon" aria-hidden="true">
                  <UserIcon size={20} />
                </div>
                <div>
                  <h3 className="perfil-section-title">Dados Pessoais</h3>
                  <p className="perfil-section-desc">
                    Mantenha seu nome e e-mail sempre atualizados para receber notificações.
                  </p>
                </div>
              </div>

              <div className="perfil-fields-group">
                <Field label="Nome Completo">
                  <div className="input-with-icon-wrap">
                    <span className="input-icon-left" aria-hidden="true">
                      <UserIcon size={16} />
                    </span>
                    <TextInput
                      type="text"
                      required
                      value={nome}
                      onChange={(e) => setNome(e.target.value)}
                      placeholder="Ex: Carlos Eduardo Menezes"
                    />
                  </div>
                </Field>

                <Field label="Endereço de E-mail">
                  <div className="input-with-icon-wrap">
                    <span className="input-icon-left" aria-hidden="true">
                      <MailIcon size={16} />
                    </span>
                    <TextInput
                      type="email"
                      required
                      value={email}
                      onChange={(e) => setEmail(e.target.value)}
                      placeholder="seu.email@exemplo.com"
                    />
                  </div>
                  <span className="helper-text">
                    Este e-mail é utilizado para efetuar login na plataforma.
                  </span>
                </Field>
              </div>
            </section>

            {/* Seção 2: Segurança & Senha */}
            <section className="perfil-section-card">
              <div className="perfil-section-header">
                <div className="perfil-section-icon" aria-hidden="true">
                  <LockIcon size={20} />
                </div>
                <div>
                  <h3 className="perfil-section-title">Segurança de Acesso</h3>
                  <p className="perfil-section-desc">
                    Altere sua senha de acesso. Deixe os campos em branco se desejar manter a senha atual.
                  </p>
                </div>
              </div>

              <div className="perfil-fields-group">
                <Field label="Senha Atual">
                  <div className="input-with-icon-wrap">
                    <span className="input-icon-left" aria-hidden="true">
                      <LockIcon size={16} />
                    </span>
                    <TextInput
                      type={showSenhaAtual ? 'text' : 'password'}
                      value={senhaAtual}
                      onChange={(e) => setSenhaAtual(e.target.value)}
                      placeholder="Informe sua senha atual"
                      autoComplete="current-password"
                    />
                    <button
                      type="button"
                      className="password-eye-toggle"
                      onClick={() => setShowSenhaAtual((v) => !v)}
                      aria-label={showSenhaAtual ? 'Ocultar senha atual' : 'Mostrar senha atual'}
                    >
                      {showSenhaAtual ? <EyeOffIcon size={18} /> : <EyeIcon size={18} />}
                    </button>
                  </div>
                </Field>

                <div className="perfil-passwords-row">
                  <Field label="Nova Senha">
                    <div className="input-with-icon-wrap">
                      <span className="input-icon-left" aria-hidden="true">
                        <LockIcon size={16} />
                      </span>
                      <TextInput
                        type={showNovaSenha ? 'text' : 'password'}
                        value={novaSenha}
                        onChange={(e) => setNovaSenha(e.target.value)}
                        placeholder="Mínimo 8 caracteres (letras e números)"
                        autoComplete="new-password"
                      />
                      <button
                        type="button"
                        className="password-eye-toggle"
                        onClick={() => setShowNovaSenha((v) => !v)}
                        aria-label={showNovaSenha ? 'Ocultar nova senha' : 'Mostrar nova senha'}
                      >
                        {showNovaSenha ? <EyeOffIcon size={18} /> : <EyeIcon size={18} />}
                      </button>
                    </div>
                  </Field>

                  <Field label="Confirmar Nova Senha">
                    <div className="input-with-icon-wrap">
                      <span className="input-icon-left" aria-hidden="true">
                        <LockIcon size={16} />
                      </span>
                      <TextInput
                        type={showConfirmarSenha ? 'text' : 'password'}
                        value={confirmarNovaSenha}
                        onChange={(e) => setConfirmarNovaSenha(e.target.value)}
                        placeholder="Repita a nova senha"
                        autoComplete="new-password"
                      />
                      <button
                        type="button"
                        className="password-eye-toggle"
                        onClick={() => setShowConfirmarSenha((v) => !v)}
                        aria-label={showConfirmarSenha ? 'Ocultar confirmação' : 'Mostrar confirmação'}
                      >
                        {showConfirmarSenha ? <EyeOffIcon size={18} /> : <EyeIcon size={18} />}
                      </button>
                    </div>
                  </Field>
                </div>
              </div>
            </section>

            {/* Ações do Formulário */}
            <div className="perfil-actions-bar">
              <Button type="submit" variant="primary" disabled={saving}>
                {saving ? 'Salvando Alterações...' : 'Salvar Alterações'}
              </Button>
              <Button type="button" variant="ghost" onClick={handleReset} disabled={saving}>
                Descartar Alterações
              </Button>
            </div>
          </form>
        </main>

        {/* Coluna Lateral: Resumo da Garagem e Atalhos */}
        <aside className="perfil-sidebar">
          {/* Card Resumo Garagem */}
          <div className="perfil-side-card">
            <h4 className="perfil-side-title">Garagem Virtual</h4>
            <p className="perfil-side-text">
              Sua garagem ajuda o RadarPeças a sugerir apenas peças compatíveis com sua moto.
            </p>

            <div className="perfil-garage-stats">
              <div className="perfil-stat-item">
                <span className="perfil-stat-number">{totalMotos !== null ? totalMotos : '—'}</span>
                <span className="perfil-stat-label">
                  {totalMotos === 1 ? 'Moto Cadastrada' : 'Motos Cadastradas'}
                </span>
              </div>
            </div>

            {activeMoto ? (
              <div className="perfil-active-moto-box">
                <span className="perfil-active-moto-tag">Moto Ativa para Busca</span>
                <strong className="perfil-active-moto-name">
                  {activeMoto.marca} {activeMoto.modelo} ({activeMoto.anoFabricacao})
                </strong>
                {activeMoto.apelido && (
                  <span className="perfil-active-moto-alias">"{activeMoto.apelido}"</span>
                )}
              </div>
            ) : null}

            <Link to="/garagem" className="btn btn-outline btn-block" style={{ marginTop: 16 }}>
              Acessar Minha Garagem
            </Link>
          </div>

          {/* Card Segurança e Boas Práticas */}
          <div className="perfil-side-card">
            <h4 className="perfil-side-title">Dica de Segurança</h4>
            <p className="perfil-side-text">
              Utilize uma senha com pelo menos 8 caracteres combinando letras e números para maior
              proteção da sua conta.
            </p>
          </div>

          {/* Encerramento da Sessão */}
          <div className="perfil-side-card">
            <h4 className="perfil-side-title">Sessão</h4>
            <p className="perfil-side-text">
              Deseja encerrar seu acesso neste dispositivo?
            </p>
            <Button
              type="button"
              variant="outline"
              className="btn-block"
              style={{ marginTop: 12 }}
              onClick={handleLogout}
            >
              Sair da Conta
            </Button>
          </div>

          {/* Encerramento de Conta (LGPD) */}
          <div className="perfil-side-card perfil-danger-zone">
            <h4 className="perfil-side-title" style={{ color: 'var(--danger-text)' }}>
              Encerrar Conta (LGPD)
            </h4>
            <p className="perfil-side-text">
              Exclua definitivamente sua conta e seus dados pessoais do RadarPeças. Esta ação é
              irreversível.
            </p>
            <Button
              type="button"
              variant="danger"
              className="btn-block"
              style={{ marginTop: 12 }}
              onClick={openDeleteModal}
            >
              Excluir minha conta
            </Button>
          </div>
        </aside>
      </div>

      {deleteModalOpen && (
        <div className="modal-backdrop" onClick={closeDeleteModal}>
          <div
            role="dialog"
            aria-modal="true"
            aria-labelledby={deleteTitleId}
            className="modal-card"
            onClick={(e) => e.stopPropagation()}
          >
            <div className="modal-header">
              <div style={{ display: 'flex', alignItems: 'center', gap: 10 }}>
                <AlertTriangle size={22} color="var(--accent-red)" aria-hidden="true" />
                <h3 id={deleteTitleId} className="modal-title">
                  Excluir conta permanentemente
                </h3>
              </div>
              <button
                type="button"
                className="modal-close-btn"
                onClick={closeDeleteModal}
                disabled={deletingAccount}
                aria-label="Fechar confirmação de exclusão de conta"
              >
                <X size={18} aria-hidden="true" />
              </button>
            </div>

            <p style={{ fontSize: '0.9rem', lineHeight: 1.5, marginBottom: 14 }}>
              Em conformidade com a LGPD, todos os seus dados cadastrais, veículos da Garagem
              Virtual e avaliações publicadas serão removidos permanentemente.
              {user?.tipoUsuario === 'LOJISTA'
                ? ' Como esta é uma conta de lojista, a loja vinculada, o estoque e as estatísticas também serão excluídos.'
                : ''}
            </p>

            <form onSubmit={handleConfirmDeleteAccount} className="form" noValidate>
              <Field label="Confirme sua senha atual">
                <div className="input-with-icon-wrap">
                  <span className="input-icon-left" aria-hidden="true">
                    <LockIcon size={16} />
                  </span>
                  <TextInput
                    type={showDeletePassword ? 'text' : 'password'}
                    value={deletePassword}
                    onChange={(e) => setDeletePassword(e.target.value)}
                    placeholder="Digite sua senha atual"
                    autoComplete="current-password"
                    disabled={deletingAccount}
                    required
                  />
                  <button
                    type="button"
                    className="password-eye-toggle"
                    onClick={() => setShowDeletePassword((v) => !v)}
                    aria-label={
                      showDeletePassword ? 'Ocultar senha atual' : 'Mostrar senha atual'
                    }
                  >
                    {showDeletePassword ? <EyeOffIcon size={18} /> : <EyeIcon size={18} />}
                  </button>
                </div>
              </Field>

              <label className="danger-confirm-checkbox">
                <input
                  type="checkbox"
                  checked={deleteConfirmChecked}
                  onChange={(e) => setDeleteConfirmChecked(e.target.checked)}
                  disabled={deletingAccount}
                />
                <span>Entendo que esta ação é permanente e não pode ser desfeita.</span>
              </label>

              {deleteError && (
                <div className="perfil-alert-error" role="alert" style={{ marginBottom: 0 }}>
                  <span>{deleteError}</span>
                </div>
              )}

              <div className="modal-actions">
                <Button
                  type="button"
                  variant="ghost"
                  onClick={closeDeleteModal}
                  disabled={deletingAccount}
                >
                  Cancelar
                </Button>
                <Button
                  type="submit"
                  className="btn-danger-solid"
                  disabled={deletingAccount || !deletePassword || !deleteConfirmChecked}
                >
                  {deletingAccount ? 'Excluindo conta...' : 'Excluir conta permanentemente'}
                </Button>
              </div>
            </form>
          </div>
        </div>
      )}
    </div>
  );
}
