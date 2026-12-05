import React, { useEffect } from 'react';

export function EventDetailsModal({ pozycja, onClose }) {
    useEffect(() => {
        if (!pozycja) return;
        const handleKeyDown = (e) => {
            if (e.key === 'Escape') onClose();
        };
        window.addEventListener('keydown', handleKeyDown);
        return () => window.removeEventListener('keydown', handleKeyDown);
    }, [pozycja, onClose]);

    if (!pozycja) return null;

    const { wydarzenie, czyZapisany, czyOrganizator, czyKonfliktTerminu, czyKonfliktMiejsca } = pozycja;
    const start = new Date(wydarzenie.dataRozpoczecia);
    const end = new Date(start.getTime() + (wydarzenie.czasTrwaniaMin || 60) * 60000);

    return (
        <div className="modal-backdrop" role="dialog" aria-modal="true" aria-labelledby="event-modal-title" onClick={onClose}>
            <div className="modal" onClick={(e) => e.stopPropagation()}>
                <div className="modal-header">
                    <div className="details-title-wrap">
                        <h2 id="event-modal-title">{wydarzenie.tytul}</h2>
                    </div>
                    <button type="button" className="btn btn-secondary btn-sm" onClick={onClose} aria-label="Zamknij szczegóły">
                        Zamknij
                    </button>
                </div>

                <div className="modal-body">
                    {(czyKonfliktTerminu || czyKonfliktMiejsca) && (
                        <div className="alert alert-error" role="alert">
                            {czyKonfliktMiejsca
                                ? 'Wykryto konflikt terminu oraz miejsca (lokalizacja zajęta w tym samym czasie).'
                                : 'Wykryto konflikt terminu (wydarzenie nakłada się czasowo z innym wydarzeniem).'}
                        </div>
                    )}

                    <div className="details-grid">
                        <div>
                            <div className="detail-label">Data i godziny</div>
                            <div className="detail-value">
                                {start.toLocaleDateString('pl-PL')} • {start.toLocaleTimeString('pl-PL', { hour: '2-digit', minute: '2-digit' })}
                                {' – '}
                                {end.toLocaleTimeString('pl-PL', { hour: '2-digit', minute: '2-digit' })} ({wydarzenie.czasTrwaniaMin} min)
                            </div>
                        </div>
                        <div>
                            <div className="detail-label">Lokalizacja</div>
                            <div className="detail-value">{wydarzenie.lokalizacja || 'Nie określono'}</div>
                        </div>
                        <div>
                            <div className="detail-label">Twoja rola w wydarzeniu</div>
                            <div className="detail-value">
                                {czyOrganizator ? 'Organizator wydarzenia' : czyZapisany ? 'Zapisany uczestnik' : 'Podgląd publiczny'}
                            </div>
                        </div>
                        <div>
                            <div className="detail-label">Status</div>
                            <div className="detail-value">{wydarzenie.status}</div>
                        </div>
                    </div>

                    {wydarzenie.krotkiOpis && (
                        <div className="details-description">
                            <div className="detail-label">Opis</div>
                            <p>{wydarzenie.krotkiOpis}</p>
                        </div>
                    )}
                </div>

                <div className="modal-footer">
                    <div className="action-group">
                        <button type="button" className="btn btn-primary" onClick={onClose}>
                            OK
                        </button>
                    </div>
                </div>
            </div>
        </div>
    );
}