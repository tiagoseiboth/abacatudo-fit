import { X } from 'lucide-react';
import { useState, type FormEvent } from 'react';
import { GROUP_ICON_OPTIONS, type GroupIconKey } from '../../domain/models';

interface CreateGroupModalProps {
  onClose: () => void;
  onCreate: (name: string, description: string, iconKey: GroupIconKey) => Promise<void>;
}

export function CreateGroupModal({ onClose, onCreate }: CreateGroupModalProps) {
  const [name, setName] = useState('');
  const [description, setDescription] = useState('');
  const [iconKey, setIconKey] = useState<GroupIconKey>('avocado');
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const handleSubmit = async (e: FormEvent) => {
    e.preventDefault();
    if (!name.trim()) {
      setError('Informe o nome do grupo.');
      return;
    }
    setSaving(true);
    try {
      await onCreate(name.trim(), description.trim(), iconKey);
      onClose();
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Erro ao criar grupo.');
    } finally {
      setSaving(false);
    }
  };

  return (
    <div className="modal-backdrop" role="dialog" aria-modal="true" aria-labelledby="create-group-title">
      <div className="modal-sheet">
        <div className="modal-header">
          <h2 id="create-group-title">Novo grupo</h2>
          <button type="button" className="icon-btn" onClick={onClose} aria-label="Fechar">
            <X size={20} />
          </button>
        </div>

        <form onSubmit={handleSubmit} className="modal-body stack-md">
          <div className="field">
            <label htmlFor="grp-name">Nome</label>
            <input id="grp-name" className="input" placeholder="Ex.: Turma da Academia" value={name} onChange={(e) => setName(e.target.value)} />
          </div>
          <div className="field">
            <label htmlFor="grp-desc">Descrição (opcional)</label>
            <input id="grp-desc" className="input" placeholder="Meta ou regras do grupo" value={description} onChange={(e) => setDescription(e.target.value)} />
          </div>
          <div className="field">
            <label>Ícone</label>
            <div className="row-wrap">
              {GROUP_ICON_OPTIONS.map((opt) => (
                <button
                  key={opt.key}
                  type="button"
                  className={`chip${iconKey === opt.key ? ' active' : ''}`}
                  onClick={() => setIconKey(opt.key)}
                >
                  <span>{opt.emoji}</span>
                  <span>{opt.label}</span>
                </button>
              ))}
            </div>
          </div>
          {error && <div className="alert-box error">{error}</div>}
          <button type="submit" className="btn btn-primary btn-full" disabled={saving}>
            {saving ? 'Criando...' : 'Criar grupo'}
          </button>
        </form>
      </div>
    </div>
  );
}
