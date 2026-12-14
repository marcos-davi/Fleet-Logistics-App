import { useEffect, useMemo, useState } from "react";

const money = new Intl.NumberFormat("es-ES", {
  style: "currency",
  currency: "EUR",
});

const shipmentTypeLabels = {
  StandardParcel: "Paquete estándar",
  ExpressEnvelope: "Sobre exprés",
  RefrigeratedCargo: "Carga refrigerada",
  HeavyPallet: "Palé pesado",
  VehicleTransport: "Transporte de vehículos",
};

async function apiRequest(path, { method = "GET", body, signal } = {}) {
  let response;
  try {
    response = await fetch(path, {
      method,
      signal,
      headers: body ? { "Content-Type": "application/json" } : undefined,
      body: body ? JSON.stringify(body) : undefined,
    });
  } catch (error) {
    if (error.name === "AbortError") throw error;
    throw new Error("No se pudo conectar con Java. Comprueba que LogisticsApiMain está ejecutándose.");
  }

  if (response.status === 204) return null;
  const text = await response.text();
  const data = text ? JSON.parse(text) : null;
  if (!response.ok) {
    throw new Error(data?.error ?? `La API respondió con un error (${response.status}).`);
  }
  return data;
}

function shipmentDetails(shipment) {
  switch (shipment.type) {
    case "StandardParcel":
      return `${shipment.zone} · ${shipment.fragile ? "Frágil" : "No frágil"}`;
    case "ExpressEnvelope":
      return `${shipment.city} · ${shipment.urgentMorning ? "Entrega urgente por la mañana" : "Entrega estándar"}`;
    case "RefrigeratedCargo":
      return `${shipment.cargoType} · ${shipment.deepFreeze ? "Ultracongelado" : "Refrigerado"}`;
    case "HeavyPallet":
      return shipment.weightCategory;
    case "VehicleTransport":
      return `${shipment.vehicleType} · ${shipment.enclosedTrailer ? "Remolque cerrado" : "Remolque abierto"}`;
    default:
      return "Envío";
  }
}

function Icon({ name, size = 20 }) {
  const paths = {
    box: (
      <>
        <path d="m3.5 7 8.5 4.5L20.5 7" />
        <path d="M12 21.5V11.5" />
        <path d="m20.5 7-8.5-4.5L3.5 7v10L12 21.5l8.5-4.5z" />
      </>
    ),
    truck: (
      <>
        <path d="M3 6h11v11H3z" />
        <path d="M14 10h4l3 3v4h-7z" />
        <circle cx="7.5" cy="18" r="2" />
        <circle cx="18" cy="18" r="2" />
      </>
    ),
    coin: (
      <>
        <circle cx="12" cy="12" r="9" />
        <path d="M15.5 8.5c-.6-.7-1.6-1-3-1-1.7 0-2.8.8-2.8 2s1 1.8 2.8 2.2 2.8 1 2.8 2.2-1.1 2.1-2.9 2.1c-1.4 0-2.5-.4-3.2-1.2M12.4 5.7v12.6" />
      </>
    ),
    pin: (
      <>
        <path d="M20 10c0 5-8 11-8 11S4 15 4 10a8 8 0 1 1 16 0Z" />
        <circle cx="12" cy="10" r="2.5" />
      </>
    ),
    clock: (
      <>
        <circle cx="12" cy="12" r="9" />
        <path d="M12 7v5l3 2" />
      </>
    ),
    arrow: (
      <>
        <path d="M7 17 17 7M8 7h9v9" />
      </>
    ),
    refresh: (
      <>
        <path d="M20 7v5h-5" />
        <path d="M4.8 9A7.5 7.5 0 0 1 18 6l2 2M4 17v-5h5" />
        <path d="M19.2 15A7.5 7.5 0 0 1 6 18l-2-2" />
      </>
    ),
    plus: <path d="M12 5v14M5 12h14" />,
    trash: (
      <>
        <path d="M3 6h18M8 6V4h8v2M19 6l-1 14H6L5 6" />
        <path d="M10 11v5M14 11v5" />
      </>
    ),
  };

  return (
    <svg
      aria-hidden="true"
      width={size}
      height={size}
      viewBox="0 0 24 24"
      fill="none"
      stroke="currentColor"
      strokeWidth="1.7"
      strokeLinecap="round"
      strokeLinejoin="round"
    >
      {paths[name]}
    </svg>
  );
}

function Modal({ title, onClose, children }) {
  return (
    <div
      className="modal-backdrop"
      onMouseDown={(event) => {
        if (event.target === event.currentTarget) onClose();
      }}
    >
      <section className="modal-card" role="dialog" aria-modal="true" aria-label={title}>
        <header className="modal-heading">
          <div>
            <span className="section-eyebrow">GESTIÓN DE FLOTA</span>
            <h2>{title}</h2>
          </div>
          <button className="modal-close" type="button" onClick={onClose} aria-label="Cerrar">
            ×
          </button>
        </header>
        {children}
      </section>
    </div>
  );
}

function DriverDialog({ onClose, onSave, busy, error }) {
  const [name, setName] = useState("");
  const [licenseId, setLicenseId] = useState("");

  return (
    <Modal title="Registrar conductor" onClose={onClose}>
      <form
        className="modal-form"
        onSubmit={(event) => {
          event.preventDefault();
          onSave({ name, licenseId });
        }}
      >
        {error && <div className="modal-error" role="alert">{error}</div>}
        <label className="form-field">
          <span>Nombre completo</span>
          <input autoFocus required value={name} onChange={(event) => setName(event.target.value)} />
        </label>
        <label className="form-field">
          <span>Identificador / licencia</span>
          <input required value={licenseId} onChange={(event) => setLicenseId(event.target.value)} />
        </label>
        <div className="modal-actions">
          <button className="button button-secondary" type="button" onClick={onClose}>Cancelar</button>
          <button className="button button-primary" type="submit" disabled={busy}>
            {busy ? "Guardando…" : "Crear conductor"}
          </button>
        </div>
      </form>
    </Modal>
  );
}

function ShipmentDialog({ onClose, onSave, busy, error }) {
  const [type, setType] = useState("StandardParcel");

  const handleSubmit = (event) => {
    event.preventDefault();
    const formData = new FormData(event.currentTarget);
    const values = Object.fromEntries(formData.entries());
    const booleanFields = {
      StandardParcel: "fragile",
      ExpressEnvelope: "urgentMorning",
      RefrigeratedCargo: "deepFreeze",
      VehicleTransport: "enclosedTrailer",
    };
    const booleanField = booleanFields[type];
    if (booleanField) values[booleanField] = formData.get(booleanField) === "on";
    onSave({ ...values, type });
  };

  return (
    <Modal title="Asignar envío" onClose={onClose}>
      <form className="modal-form" onSubmit={handleSubmit}>
        {error && <div className="modal-error" role="alert">{error}</div>}
        <label className="form-field">
          <span>Tipo de envío</span>
          <select value={type} onChange={(event) => setType(event.target.value)}>
            {Object.entries(shipmentTypeLabels).map(([value, label]) => (
              <option key={value} value={value}>{label}</option>
            ))}
          </select>
        </label>
        <label className="form-field">
          <span>Código de seguimiento</span>
          <input name="trackingCode" autoFocus required />
        </label>
        <label className="form-field">
          <span>Destino <em>Opcional</em></span>
          <input name="destination" />
        </label>
        {type === "StandardParcel" && (
          <>
            <label className="form-field">
              <span>Zona</span>
              <select name="zone"><option>Local</option><option>International</option></select>
            </label>
            <label className="checkbox-field"><input name="fragile" type="checkbox" /> Envío frágil</label>
          </>
        )}
        {type === "ExpressEnvelope" && (
          <>
            <label className="form-field"><span>Ciudad</span><input name="city" required /></label>
            <label className="checkbox-field"><input name="urgentMorning" type="checkbox" /> Entrega urgente por la mañana</label>
          </>
        )}
        {type === "RefrigeratedCargo" && (
          <>
            <label className="form-field">
              <span>Tipo de carga</span>
              <select name="cargoType"><option>General</option><option>Pharma</option></select>
            </label>
            <label className="checkbox-field"><input name="deepFreeze" type="checkbox" /> Requiere ultracongelación</label>
          </>
        )}
        {type === "HeavyPallet" && (
          <label className="form-field">
            <span>Categoría de peso</span>
            <select name="weightCategory"><option>Standard</option><option>Overweight</option></select>
          </label>
        )}
        {type === "VehicleTransport" && (
          <>
            <label className="form-field"><span>Tipo de vehículo</span><input name="vehicleType" required /></label>
            <label className="checkbox-field"><input name="enclosedTrailer" type="checkbox" /> Remolque cerrado</label>
          </>
        )}
        <div className="modal-actions">
          <button className="button button-secondary" type="button" onClick={onClose}>Cancelar</button>
          <button className="button button-primary" type="submit" disabled={busy}>
            {busy ? "Guardando…" : "Asignar envío"}
          </button>
        </div>
      </form>
    </Modal>
  );
}

function App() {
  const [drivers, setDrivers] = useState([]);
  const [selectedLicenseId, setSelectedLicenseId] = useState("");
  const [shipments, setShipments] = useState([]);
  const [driversLoading, setDriversLoading] = useState(true);
  const [shipmentsLoading, setShipmentsLoading] = useState(false);
  const [driversError, setDriversError] = useState("");
  const [shipmentsError, setShipmentsError] = useState("");
  const [actionError, setActionError] = useState("");
  const [notice, setNotice] = useState("");
  const [dialog, setDialog] = useState("");
  const [actionBusy, setActionBusy] = useState(false);
  const [shipmentRevision, setShipmentRevision] = useState(0);

  useEffect(() => {
    const controller = new AbortController();
    apiRequest("/api/drivers", { signal: controller.signal })
      .then((data) => {
        setDrivers(data.drivers);
        setSelectedLicenseId(data.drivers[0]?.licenseId ?? "");
      })
      .catch((error) => {
        if (error.name !== "AbortError") setDriversError(error.message);
      })
      .finally(() => {
        if (!controller.signal.aborted) setDriversLoading(false);
      });

    return () => controller.abort();
  }, []);

  useEffect(() => {
    if (!selectedLicenseId) {
      setShipments([]);
      setShipmentsError("");
      setShipmentsLoading(false);
      return undefined;
    }

    const controller = new AbortController();
    setShipments([]);
    setShipmentsError("");
    setShipmentsLoading(true);
    apiRequest(
      `/api/drivers/${encodeURIComponent(selectedLicenseId)}/shipments`,
      { signal: controller.signal },
    )
      .then((data) => setShipments(data.shipments))
      .catch((error) => {
        if (error.name !== "AbortError") setShipmentsError(error.message);
      })
      .finally(() => {
        if (!controller.signal.aborted) setShipmentsLoading(false);
      });

    return () => controller.abort();
  }, [selectedLicenseId, shipmentRevision]);

  const handleSaveDriver = async ({ name, licenseId }) => {
    setActionBusy(true);
    setActionError("");
    setNotice("");
    try {
      const driver = await apiRequest("/api/drivers", {
        method: "POST",
        body: { name, licenseId },
      });
      setDrivers((current) => [...current, driver]);
      setSelectedLicenseId(driver.licenseId);
      setDialog("");
      setNotice(`Conductor ${driver.name} registrado.`);
    } catch (error) {
      setActionError(error.message);
    } finally {
      setActionBusy(false);
    }
  };

  const handleRemoveDriver = async () => {
    if (!selectedDriver || !window.confirm(`¿Eliminar a ${selectedDriver.name} y sus envíos?`)) return;
    setActionBusy(true);
    setActionError("");
    setNotice("");
    try {
      await apiRequest(`/api/drivers/${encodeURIComponent(selectedLicenseId)}`, { method: "DELETE" });
      const remainingDrivers = drivers.filter((driver) => driver.licenseId !== selectedLicenseId);
      setDrivers(remainingDrivers);
      setSelectedLicenseId(remainingDrivers[0]?.licenseId ?? "");
      setShipments([]);
      setNotice("Conductor eliminado.");
    } catch (error) {
      setActionError(error.message);
    } finally {
      setActionBusy(false);
    }
  };

  const handleSaveShipment = async (shipment) => {
    setActionBusy(true);
    setActionError("");
    setNotice("");
    try {
      await apiRequest(`/api/drivers/${encodeURIComponent(selectedLicenseId)}/shipments`, {
        method: "POST",
        body: shipment,
      });
      setDialog("");
      setShipmentRevision((revision) => revision + 1);
      setNotice("Envío asignado correctamente.");
    } catch (error) {
      setActionError(error.message);
    } finally {
      setActionBusy(false);
    }
  };

  const handleRemoveShipment = async (trackingCode) => {
    if (!window.confirm(`¿Retirar el envío ${trackingCode}?`)) return;
    setActionBusy(true);
    setActionError("");
    setNotice("");
    try {
      await apiRequest(
        `/api/drivers/${encodeURIComponent(selectedLicenseId)}/shipments/${encodeURIComponent(trackingCode)}`,
        { method: "DELETE" },
      );
      setShipments((current) => current.filter((shipment) => shipment.trackingCode !== trackingCode));
      setNotice(`Envío ${trackingCode} retirado.`);
    } catch (error) {
      setActionError(error.message);
    } finally {
      setActionBusy(false);
    }
  };

  const selectedDriver = drivers.find(
    (driver) => driver.licenseId === selectedLicenseId,
  );
  const totalCost = useMemo(
    () => shipments.reduce((total, shipment) => total + shipment.shippingCost, 0),
    [shipments],
  );
  const apiConnected = !driversLoading && !driversError;

  return (
    <div className="app-shell">
      <aside className="sidebar">
        <a className="brand" href="/" aria-label="Fleet & Logistics, inicio">
          <span className="brand-mark"><Icon name="box" size={22} /></span>
          <span className="brand-name">fleet<span>&</span>logistics</span>
        </a>

        <div className="sidebar-label">GESTIÓN</div>
        <nav aria-label="Navegación principal">
          <a className="nav-link nav-link-active" href="#panel">
            <Icon name="truck" size={18} />
            <span>Flota y envíos</span>
          </a>
        </nav>

        <div className="sidebar-bottom">
          <div className="sidebar-note-icon"><Icon name="box" size={18} /></div>
          <p>Tu operación logística, de un vistazo.</p>
          <span>FLEET HUB · JAVA API</span>
        </div>
      </aside>

      <main className="main-content" id="panel">
        <header className="topbar">
          <div className="breadcrumb">Operaciones <span>/</span> Flota</div>
          <div className={`api-status ${apiConnected ? "is-connected" : "is-offline"}`}>
            <span className="status-dot" />
            {driversLoading ? "Conectando con Java" : apiConnected ? "API conectada" : "API desconectada"}
          </div>
        </header>

        <div className="page-content">
          <section className="page-heading">
            <div>
              <div className="eyebrow"><span /> CENTRO DE CONTROL</div>
              <h1>Panel de logística</h1>
              <p>Consulta conductores y el estado de sus envíos.</p>
            </div>
            <div className="heading-controls">
              <div className="driver-picker">
                <label htmlFor="driver-select">CONDUCTOR</label>
                <select
                  id="driver-select"
                  value={selectedLicenseId}
                  onChange={(event) => setSelectedLicenseId(event.target.value)}
                  disabled={driversLoading || drivers.length === 0}
                >
                  {drivers.length === 0 && <option value="">Sin conductores</option>}
                  {drivers.map((driver) => (
                    <option key={driver.licenseId} value={driver.licenseId}>
                      {driver.name} · {driver.licenseId}
                    </option>
                  ))}
                </select>
              </div>
              <div className="heading-buttons">
                <button className="button button-secondary" onClick={() => setDialog("driver")}>
                  <Icon name="plus" size={16} /> Nuevo conductor
                </button>
                <button
                  className="button button-primary"
                  onClick={() => setDialog("shipment")}
                  disabled={!selectedDriver}
                >
                  <Icon name="plus" size={16} /> Asignar envío
                </button>
                {selectedDriver && (
                  <button
                    className="button button-remove-driver"
                    onClick={handleRemoveDriver}
                    disabled={actionBusy}
                  >
                    <Icon name="trash" size={15} /> Eliminar
                  </button>
                )}
              </div>
            </div>
          </section>

          {(actionError || notice) && (
            <div className={`action-message ${actionError ? "action-message-error" : "action-message-success"}`}
              role={actionError ? "alert" : "status"}>
              <span>{actionError || notice}</span>
              <button onClick={() => { setActionError(""); setNotice(""); }} aria-label="Cerrar mensaje">×</button>
            </div>
          )}

          {driversError ? (
            <section className="connection-error" role="alert">
              <div className="error-symbol">!</div>
              <div>
                <h2>No se pudo cargar la flota</h2>
                <p>{driversError}</p>
                <p className="error-hint">
                  Inicia <code>level3.exercise3.LogisticsApiMain</code> en Java y vuelve a cargar esta página.
                </p>
              </div>
            </section>
          ) : (
            <>
              <section className="welcome-card">
                <div className="welcome-copy">
                  <span className="welcome-kicker">RESUMEN DE FLOTA</span>
                  <h2>{selectedDriver ? `Hola, ${selectedDriver.name.split(" ")[0]}` : "Todo bajo control"}</h2>
                  <p>
                    {selectedDriver
                      ? `Revisa la actividad y los envíos asignados a ${selectedDriver.name}.`
                      : "Registra conductores y asigna envíos desde este panel para empezar."}
                  </p>
                </div>
                <div className="welcome-art" aria-hidden="true">
                  <div className="orbit orbit-one" />
                  <div className="orbit orbit-two" />
                  <div className="art-box art-box-back" />
                  <div className="art-box art-box-front"><Icon name="box" size={52} /></div>
                  <span className="art-spark spark-one">✳</span>
                  <span className="art-spark spark-two">✦</span>
                </div>
              </section>

              <section className="metrics-grid" aria-label="Resumen del conductor">
                <article className="metric-card">
                  <div className="metric-top">
                    <span className="metric-icon metric-icon-blue"><Icon name="truck" /></span>
                    <span className="metric-caption">EN LA FLOTA</span>
                  </div>
                  <div className="metric-value">{driversLoading ? "—" : drivers.length}</div>
                  <div className="metric-label">Conductores registrados</div>
                </article>
                <article className="metric-card">
                  <div className="metric-top">
                    <span className="metric-icon metric-icon-violet"><Icon name="box" /></span>
                    <span className="metric-caption">ASIGNADOS</span>
                  </div>
                  <div className="metric-value">{shipmentsLoading ? "—" : shipments.length}</div>
                  <div className="metric-label">Envíos de este conductor</div>
                </article>
                <article className="metric-card">
                  <div className="metric-top">
                    <span className="metric-icon metric-icon-green"><Icon name="coin" /></span>
                    <span className="metric-caption">COSTE ESTIMADO</span>
                  </div>
                  <div className="metric-value metric-money">
                    {shipmentsLoading ? "—" : money.format(totalCost)}
                  </div>
                  <div className="metric-label">Total de sus envíos</div>
                </article>
              </section>

              <section className="shipments-section">
                <div className="section-heading">
                  <div>
                    <div className="section-eyebrow">SEGUIMIENTO</div>
                    <h2>Envíos asignados</h2>
                  </div>
                  {selectedDriver && (
                    <div className="driver-chip">
                      <span className="avatar">{selectedDriver.name.slice(0, 1).toUpperCase()}</span>
                      <span>{selectedDriver.licenseId}</span>
                    </div>
                  )}
                </div>

                {shipmentsError ? (
                  <div className="inline-error" role="alert">{shipmentsError}</div>
                ) : shipmentsLoading || driversLoading ? (
                  <div className="loading-state" aria-live="polite">
                    <span className="spinner" />
                    Cargando envíos…
                  </div>
                ) : !selectedDriver ? (
                  <div className="empty-state">
                    <span className="empty-icon"><Icon name="truck" size={25} /></span>
                    <h3>Aún no hay conductores</h3>
                    <p>Registra un conductor desde el panel para empezar a gestionar su flota.</p>
                    <button className="button button-primary empty-action" onClick={() => setDialog("driver")}>
                      <Icon name="plus" size={16} /> Registrar conductor
                    </button>
                  </div>
                ) : shipments.length === 0 ? (
                  <div className="empty-state">
                    <span className="empty-icon"><Icon name="box" size={25} /></span>
                    <h3>Sin envíos asignados</h3>
                    <p>Este conductor todavía no tiene envíos. Asígnale uno desde el panel.</p>
                  </div>
                ) : (
                  <div className="shipment-table-wrap">
                    <table className="shipment-table">
                      <thead>
                        <tr>
                          <th>ENVÍO</th>
                          <th>DESTINO</th>
                          <th>ENTREGA</th>
                          <th className="align-right">COSTE</th>
                          <th className="align-right">ACCIÓN</th>
                        </tr>
                      </thead>
                      <tbody>
                        {shipments.map((shipment) => (
                          <tr key={shipment.trackingCode}>
                            <td>
                              <div className="shipment-primary">
                                <span className="shipment-icon"><Icon name="box" size={17} /></span>
                                <div>
                                  <span className="tracking-code">{shipment.trackingCode}</span>
                                  <span className="shipment-description">
                                    {shipmentTypeLabels[shipment.type] ?? shipment.type}
                                  </span>
                                  <span className="shipment-details">{shipmentDetails(shipment)}</span>
                                </div>
                              </div>
                            </td>
                            <td>
                              <span className="destination">
                                <Icon name="pin" size={15} />
                                {shipment.destination || "No especificado"}
                              </span>
                            </td>
                            <td>
                              <span className="delivery-time">
                                <Icon name="clock" size={15} />
                                {shipment.estimatedDays} {shipment.estimatedDays === 1 ? "día" : "días"}
                              </span>
                            </td>
                            <td className="align-right cost-cell">{money.format(shipment.shippingCost)}</td>
                            <td className="align-right">
                              <button
                                className="icon-button"
                                onClick={() => handleRemoveShipment(shipment.trackingCode)}
                                disabled={actionBusy}
                                aria-label={`Retirar envío ${shipment.trackingCode}`}
                                title="Retirar envío"
                              >
                                <Icon name="trash" size={16} />
                              </button>
                            </td>
                          </tr>
                        ))}
                      </tbody>
                    </table>
                  </div>
                )}
              </section>

              <footer className="page-footer">
                <span>Los datos se sincronizan con la aplicación Java en ejecución.</span>
                <span className="footer-live"><span className="status-dot" /> Conexión local segura</span>
              </footer>
            </>
          )}
        </div>
      </main>
      {dialog === "driver" && (
        <DriverDialog
          onClose={() => setDialog("")}
          onSave={handleSaveDriver}
          busy={actionBusy}
          error={actionError}
        />
      )}
      {dialog === "shipment" && (
        <ShipmentDialog
          onClose={() => setDialog("")}
          onSave={handleSaveShipment}
          busy={actionBusy}
          error={actionError}
        />
      )}
    </div>
  );
}

export default App;
