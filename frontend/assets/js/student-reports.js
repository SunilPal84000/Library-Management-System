window.StudentReportsUI = {
  escapeHtml(str) {
    if (str === null || str === undefined) return '';
    return String(str)
      .replace(/&/g, '&amp;')
      .replace(/</g, '&lt;')
      .replace(/>/g, '&gt;')
      .replace(/"/g, '&quot;')
      .replace(/'/g, '&#39;');
  },

  formatHours(val) {
    const num = Number(val || 0);
    if (Number.isNaN(num)) return '0 hrs';
    const clean = Number.isInteger(num) ? num.toString() : parseFloat(num.toFixed(2)).toString();
    return `${clean} ${num === 1 ? 'hr' : 'hrs'}`;
  },

  formatTime(dt) {
    if (!dt) return '-';
    return new Date(dt).toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' });
  },

  perfBadgeClass(perf) {
    if (!perf) return 'bg-secondary';
    const p = perf.toLowerCase();
    if (p === 'excellent') return 'bg-primary';
    if (p === 'good') return 'bg-success';
    if (p === 'average') return 'bg-warning text-dark';
    if (p === 'needs attention') return 'bg-danger';
    return 'bg-secondary';
  },

  populateMonthSelect(selectEl, selectedMonth) {
    const months = [
      'January', 'February', 'March', 'April', 'May', 'June',
      'July', 'August', 'September', 'October', 'November', 'December'
    ];
    selectEl.innerHTML = months.map((m, idx) =>
      `<option value="${idx + 1}" ${idx + 1 === selectedMonth ? 'selected' : ''}>${m}</option>`
    ).join('');
  },

  renderDailyReport(containerEl, data, options = {}) {
    if (!containerEl) return;
    const isPresent = (data.attendanceStatus || '').toLowerCase() === 'present';
    const attColor = isPresent ? 'text-success' : 'text-danger';
    const attIconBg = isPresent ? 'success' : 'danger';
    const hwText = `${data.homeworkCompleted}/${data.homeworkAssigned}`;
    const timeHint = isPresent
      ? `In: ${this.formatTime(data.checkInTime)}${data.checkOutTime ? ' · Out: ' + this.formatTime(data.checkOutTime) : ''}`
      : 'No check-in logged';

    const subjectRows = (data.subjectBreakdown || []).length === 0
      ? `<tr><td colspan="5" class="text-center py-4 text-muted">No study sessions logged for ${this.escapeHtml(data.formattedDate)}.</td></tr>`
      : data.subjectBreakdown.map(s => `
          <tr>
            <td class="fw-semibold">${this.escapeHtml(s.subjectName)}</td>
            <td class="fw-bold text-primary">${this.formatHours(s.studyHours)}</td>
            <td>${s.homeworkCompleted}/${s.homeworkAssigned}</td>
            <td>${this.escapeHtml(s.testSummary || '-')}</td>
            <td><span class="badge ${this.perfBadgeClass(s.performanceRating)}">${this.escapeHtml(s.performanceRating)}</span></td>
          </tr>
        `).join('');

    const entryRows = (data.entries || []).length === 0
      ? ''
      : `
        <div class="card card-custom mt-4">
          <div class="card-header"><span>Individual Study, Homework &amp; Test Logs (${data.entries.length})</span></div>
          <div class="table-responsive">
            <table class="table table-custom table-hover align-middle mb-0">
              <thead>
                <tr>
                  <th>Subject</th>
                  <th>Study Time</th>
                  <th>Homework</th>
                  <th>Test Marks</th>
                  <th>Performance</th>
                  <th>Remarks</th>
                  ${options.deleteHandlerName ? '<th class="no-print">Action</th>' : ''}
                </tr>
              </thead>
              <tbody>
                ${data.entries.map(e => `
                  <tr>
                    <td class="fw-semibold">${this.escapeHtml(e.subjectName)}</td>
                    <td>${this.formatHours(e.studyHours)}</td>
                    <td>${e.homeworkCompleted}/${e.homeworkAssigned}</td>
                    <td>${e.testMarksObtained !== null && e.testMaxMarks !== null
                      ? `${this.escapeHtml(e.testName || 'Test')}: <strong>${e.testMarksObtained}/${e.testMaxMarks}</strong>`
                      : '-'}</td>
                    <td><span class="badge ${this.perfBadgeClass(e.performanceRating)}">${this.escapeHtml(e.performanceRating)}</span></td>
                    <td class="small text-muted">${this.escapeHtml(e.remarks || '-')}</td>
                    ${options.deleteHandlerName
                      ? `<td class="no-print"><button class="btn btn-sm btn-outline-danger" onclick="${options.deleteHandlerName}(${e.id})" title="Delete Entry"><i class="bi bi-trash"></i></button></td>`
                      : ''}
                  </tr>
                `).join('')}
              </tbody>
            </table>
          </div>
        </div>
      `;

    containerEl.innerHTML = `
      <div class="mb-3 d-flex justify-content-between align-items-center flex-wrap gap-2">
        <div>
          <h5 class="fw-bold mb-0"><i class="bi bi-calendar2-day text-primary me-2"></i>Daily Attendance &amp; Study Report — ${this.escapeHtml(data.formattedDate)}</h5>
          <small class="text-muted">${this.escapeHtml(data.studentName)} (<code>${this.escapeHtml(data.studentCode)}</code>)</small>
        </div>
        <span class="badge ${this.perfBadgeClass(data.dailyPerformance)} fs-6 px-3 py-2">
          Daily performance: ${this.escapeHtml(data.dailyPerformance)}
        </span>
      </div>

      <div class="row g-3 mb-4">
        <div class="col-md-3 col-6">
          <div class="stat-card">
            <div class="stat-icon ${attIconBg}"><i class="bi ${isPresent ? 'bi-person-check-fill' : 'bi-person-x-fill'}"></i></div>
            <div>
              <div class="stat-number ${attColor} fs-4">${this.escapeHtml(data.attendanceStatus)}</div>
              <div class="text-muted small">Attendance status</div>
              <div class="text-muted" style="font-size:0.72rem;">${timeHint}</div>
            </div>
          </div>
        </div>
        <div class="col-md-3 col-6">
          <div class="stat-card">
            <div class="stat-icon primary"><i class="bi bi-clock-history"></i></div>
            <div>
              <div class="stat-number text-primary fs-4">${this.formatHours(data.totalStudyHours)}</div>
              <div class="text-muted small">Study time</div>
            </div>
          </div>
        </div>
        <div class="col-md-3 col-6">
          <div class="stat-card">
            <div class="stat-icon purple"><i class="bi bi-journals"></i></div>
            <div>
              <div class="stat-number text-dark fs-4">${data.subjectsStudied}</div>
              <div class="text-muted small">Subjects studied</div>
            </div>
          </div>
        </div>
        <div class="col-md-3 col-6">
          <div class="stat-card">
            <div class="stat-icon warning"><i class="bi bi-check2-square"></i></div>
            <div>
              <div class="stat-number text-dark fs-4">${hwText}</div>
              <div class="text-muted small">Homework completed</div>
            </div>
          </div>
        </div>
      </div>

      <div class="card card-custom">
        <div class="card-header">
          <span>Subject-wise Study Time Breakdown</span>
          <span class="small text-muted">Daily performance: <strong>${this.escapeHtml(data.dailyPerformance)}</strong></span>
        </div>
        <div class="table-responsive">
          <table class="table table-custom table-hover align-middle mb-0">
            <thead>
              <tr>
                <th>Subject</th>
                <th>Study time</th>
                <th>Homework completed</th>
                <th>Test score</th>
                <th>Performance</th>
              </tr>
            </thead>
            <tbody>${subjectRows}</tbody>
          </table>
        </div>
      </div>

      ${entryRows}
    `;
  },

  renderMonthlyReport(containerEl, data) {
    if (!containerEl) return;
    const hwText = `${data.totalHomeworkCompleted}/${data.totalHomeworkAssigned}`;
    const avgTestText = data.averageTestPercentage !== null && data.averageTestPercentage !== undefined
      ? `${Number(data.averageTestPercentage).toFixed(2)}%`
      : 'N/A';

    const subjectRows = (data.subjectSummaries || []).length === 0
      ? '<tr><td colspan="5" class="text-center py-4 text-muted">No subject study hours recorded in this month.</td></tr>'
      : data.subjectSummaries.map(s => `
          <tr>
            <td class="fw-semibold">${this.escapeHtml(s.subjectName)}</td>
            <td class="fw-bold text-primary">${this.formatHours(s.totalStudyHours)}</td>
            <td>${s.sessionsCount}</td>
            <td>${s.homeworkCompleted}/${s.homeworkAssigned}</td>
            <td>${s.averageTestPercentage !== null && s.averageTestPercentage !== undefined
              ? `<span class="badge bg-info text-dark">${Number(s.averageTestPercentage).toFixed(2)}% (${s.testsTaken})</span>`
              : '-'}</td>
          </tr>
        `).join('');

    const testRows = (data.testResults || []).length === 0
      ? '<tr><td colspan="6" class="text-center py-4 text-muted">No test marks recorded for this month.</td></tr>'
      : data.testResults.map(t => `
          <tr>
            <td>${this.escapeHtml(t.testDate)}</td>
            <td class="fw-semibold">${this.escapeHtml(t.subjectName)}</td>
            <td>${this.escapeHtml(t.testName)}</td>
            <td class="fw-bold">${t.marksObtained}/${t.maxMarks}</td>
            <td><span class="badge bg-primary">${Number(t.percentage).toFixed(2)}%</span></td>
            <td><span class="badge ${this.perfBadgeClass(t.performanceRating)}">${this.escapeHtml(t.performanceRating)}</span></td>
          </tr>
        `).join('');

    const historyRows = (data.dailyAttendanceHistory || []).map(d => {
      let badgeCls = 'bg-secondary';
      if (d.status === 'Present') badgeCls = 'bg-success';
      else if (d.status === 'Absent') badgeCls = 'bg-danger';
      return `
        <tr>
          <td>${this.escapeHtml(d.date)}</td>
          <td>${this.escapeHtml(d.dayOfWeek)}</td>
          <td><span class="badge ${badgeCls}">${this.escapeHtml(d.status)}</span></td>
          <td>${this.formatTime(d.checkInTime)}</td>
          <td>${this.formatTime(d.checkOutTime)}</td>
          <td>${d.studyHours && Number(d.studyHours) > 0 ? this.formatHours(d.studyHours) : '-'}</td>
        </tr>
      `;
    }).join('');

    containerEl.innerHTML = `
      <div class="mb-3 d-flex justify-content-between align-items-center flex-wrap gap-2">
        <div>
          <h5 class="fw-bold mb-0"><i class="bi bi-calendar3 text-primary me-2"></i>Monthly Attendance Report — ${this.escapeHtml(data.monthLabel)}</h5>
          <small class="text-muted">${this.escapeHtml(data.studentName)} (<code>${this.escapeHtml(data.studentCode)}</code>${data.department ? ' · ' + this.escapeHtml(data.department) : ''})</small>
        </div>
        <span class="badge ${this.perfBadgeClass(data.overallPerformance)} fs-6 px-3 py-2">
          Progress: ${this.escapeHtml(data.overallPerformance)}
        </span>
      </div>

      <div class="row g-3 mb-4">
        <div class="col-md-3 col-6">
          <div class="stat-card">
            <div class="stat-icon success"><i class="bi bi-calendar-check"></i></div>
            <div>
              <div class="stat-number text-success">${data.presentDays}</div>
              <div class="text-muted small">Present days</div>
            </div>
          </div>
        </div>
        <div class="col-md-3 col-6">
          <div class="stat-card">
            <div class="stat-icon danger"><i class="bi bi-calendar-x"></i></div>
            <div>
              <div class="stat-number text-danger">${data.absentDays}</div>
              <div class="text-muted small">Absent days</div>
            </div>
          </div>
        </div>
        <div class="col-md-3 col-6">
          <div class="stat-card">
            <div class="stat-icon primary"><i class="bi bi-briefcase"></i></div>
            <div>
              <div class="stat-number text-primary">${data.workingDays}</div>
              <div class="text-muted small">Working days</div>
            </div>
          </div>
        </div>
        <div class="col-md-3 col-6">
          <div class="stat-card">
            <div class="stat-icon purple"><i class="bi bi-percent"></i></div>
            <div>
              <div class="stat-number text-dark">${Number(data.attendancePercentage || 0).toFixed(2)}%</div>
              <div class="text-muted small">Attendance</div>
            </div>
          </div>
        </div>
      </div>

      <!-- Monthly Study Summary Metrics -->
      <div class="row g-3 mb-4">
        <div class="col-md-4">
          <div class="card card-custom mb-0 p-3 h-100">
            <div class="text-muted small">Total study hours</div>
            <div class="fs-3 fw-bold text-primary">${this.formatHours(data.totalStudyHours)}</div>
            <small class="text-muted">${data.totalSubjectsStudied} subject(s) studied</small>
          </div>
        </div>
        <div class="col-md-4">
          <div class="card card-custom mb-0 p-3 h-100">
            <div class="text-muted small">Total homework completed</div>
            <div class="fs-3 fw-bold text-success">${hwText}</div>
            <small class="text-muted">Assigned vs completed this month</small>
          </div>
        </div>
        <div class="col-md-4">
          <div class="card card-custom mb-0 p-3 h-100">
            <div class="text-muted small">Average test marks &amp; performance</div>
            <div class="fs-3 fw-bold text-dark">${avgTestText}</div>
            <small class="text-muted">Overall rating: <strong>${this.escapeHtml(data.overallPerformance)}</strong></small>
          </div>
        </div>
      </div>

      <!-- Monthly Progress Report Narrative -->
      <div class="alert alert-light border shadow-sm mb-4">
        <div class="fw-bold text-primary mb-1"><i class="bi bi-graph-up-arrow me-1"></i> Monthly Progress Report</div>
        <div class="small text-dark">${this.escapeHtml(data.progressSummary)}</div>
      </div>

      <!-- Subject-wise study hours -->
      <div class="card card-custom mb-4">
        <div class="card-header"><span>Subject-wise Study Hours</span></div>
        <div class="table-responsive">
          <table class="table table-custom table-hover align-middle mb-0">
            <thead>
              <tr>
                <th>Subject</th>
                <th>Study Hours</th>
                <th>Sessions</th>
                <th>Homework Completed</th>
                <th>Avg Test %</th>
              </tr>
            </thead>
            <tbody>${subjectRows}</tbody>
          </table>
        </div>
      </div>

      <!-- Test marks and performance -->
      <div class="card card-custom mb-4">
        <div class="card-header"><span>Test Marks &amp; Performance</span></div>
        <div class="table-responsive">
          <table class="table table-custom table-hover align-middle mb-0">
            <thead>
              <tr>
                <th>Date</th>
                <th>Subject</th>
                <th>Assessment / Test</th>
                <th>Marks</th>
                <th>Percentage</th>
                <th>Performance</th>
              </tr>
            </thead>
            <tbody>${testRows}</tbody>
          </table>
        </div>
      </div>

      <!-- Daily attendance history -->
      <div class="card card-custom">
        <div class="card-header"><span>Daily Attendance History (${this.escapeHtml(data.monthLabel)})</span></div>
        <div class="table-responsive" style="max-height: 360px; overflow-y: auto;">
          <table class="table table-custom table-sm table-hover align-middle mb-0">
            <thead>
              <tr>
                <th>Date</th>
                <th>Day</th>
                <th>Status</th>
                <th>Check-In</th>
                <th>Check-Out</th>
                <th>Study Time</th>
              </tr>
            </thead>
            <tbody>${historyRows}</tbody>
          </table>
        </div>
      </div>
    `;
  }
};
