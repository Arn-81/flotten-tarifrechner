-- Indizes fuer die Stammdaten, seit der Datenmigration rund 130.000 Vermittler und 16.000 Rahmenvertraege:
-- sortiertes Blaettern und Vorschlaege nach Name, Auswahl der Organisationseinheiten (VD/RD) und das
-- Mitladen der Vermittler zu Rahmenvertraegen.
create index ix_vermittler_name on vermittler (name);
create index ix_vermittler_orga on vermittler (organisationseinheit);
create index ix_rahmenvertrag_kunde on rahmenvertrag (kunde_name);
create index ix_rahmenvertrag_vermittler on rahmenvertrag (vermittler_id);
